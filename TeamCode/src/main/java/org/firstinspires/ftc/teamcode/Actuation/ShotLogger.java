package org.firstinspires.ftc.teamcode.Actuation;

import com.acmerobotics.dashboard.config.Config;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.hardware.PIDFCoefficients;
import com.qualcomm.robotcore.hardware.VoltageSensor;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.internal.system.AppUtil;
import org.firstinspires.ftc.teamcode.Actuation.ActuatorControl.Actuators;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Records the launch motor speeds during every shot to a CSV file on the Control Hub.
 *
 * A new file starts when a shot starts and closes TAIL_MS after the shot finishes,
 * so you can see the flywheels recover. Files are saved in /sdcard/FIRST/ShotLogs/,
 * named shot_YYYYMMDD_HHMMSS.csv. One row per loop.
 *
 * Columns:
 *   t_ms           time since the shot started
 *   state          shooter state: START (spin-up, then feeder ramp), WAIT (feeding),
 *                  REQUEUE (feeder backward), STOP (feeder ramping down), SEQCOMPLETE (tail)
 *   start_state    START = waiting for the flywheels to reach speed, WAIT = feeder starting
 *   nectar_rpm / pollen_rpm         measured flywheel speed (encoder)
 *   nectar_set_rpm / pollen_set_rpm speed being commanded (velocity control; 0 in power control).
 *                                   Compare with the measured speed to tune the PIDF.
 *   nectar_power / pollen_power     power being sent to the flywheels
 *   feed_power     power being sent to the feeder
 *   battery_v      battery voltage
 *   nectar_amps / pollen_amps / feed_amps   current each motor draws (amps)
 *   nectar_watts / pollen_watts / feed_watts  electrical power = battery_v x amps (watts)
 *                  The current columns are blank when LOG_CURRENT is off.
 *   nectar_p / nectar_i / nectar_d / nectar_f   velocity PIDF the hub is using for Nectar
 *   pollen_p / pollen_i / pollen_d / pollen_f   velocity PIDF the hub is using for Pollen
 *
 * To see the plots, connect to the robot Wi-Fi and open http://192.168.43.1:8080/shots
 * (see ShotLogViewer). Or copy the files off with Android Studio's Device Explorer or
 * "adb pull /sdcard/FIRST/ShotLogs", then open them in Excel or Google Sheets.
 */
@Config
public class ShotLogger {

    // Turn recording on or off (also from FTC Dashboard).
    public static boolean ENABLED = true;
    // Keep recording this long (ms) after the shot finishes, to see the flywheels recover.
    public static double TAIL_MS = 500;
    // Also record motor current and power. Each current reading is a separate
    // command to the hub (~2 ms each, 3 motors), so turn this off if loop time matters.
    public static boolean LOG_CURRENT = true;

    private final LinearOpMode opmode;
    private final Actuators actuators;
    private final VoltageSensor battery;

    private BufferedWriter writer = null;
    private String fileName = "";
    private final ElapsedTime shotTime = new ElapsedTime();
    private final ElapsedTime tailTime = new ElapsedTime();
    private boolean inTail = false;

    // Summary of the last shot, shown on telemetry.
    private double nectarMinFeeding = Double.MAX_VALUE;
    private double pollenMinFeeding = Double.MAX_VALUE;
    private String lastSummary = "no shot recorded yet";

    public ShotLogger(LinearOpMode opmode, Actuators actuators) {
        this.opmode = opmode;
        this.actuators = actuators;
        VoltageSensor sensor = null;
        try {
            sensor = opmode.hardwareMap.voltageSensor.iterator().next();
        } catch (Exception e) {
            // No voltage sensor found; the battery column will be blank.
        }
        this.battery = sensor;
    }

    /**
     * Call once every loop, after the shooter state machine has run.
     * shotActive is true while a shot is in progress.
     */
    public void update(boolean shotActive, LaunchGamePeace.State state, LaunchGamePeace.State startState) {
        if (!ENABLED) {
            close();
            return;
        }

        if (shotActive) {
            inTail = false;
            if (writer == null) {
                open();
            }
        } else if (writer != null) {
            if (!inTail) {
                inTail = true;
                tailTime.reset();
            } else if (tailTime.milliseconds() > TAIL_MS) {
                close();
            }
        }

        if (writer != null) {
            writeRow(state, startState);
        }

        opmode.telemetry.addData("Shot log", writer != null ? "recording " + fileName : lastSummary);
    }

    private void open() {
        try {
            File dir = new File(AppUtil.FIRST_FOLDER, "ShotLogs");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IOException("could not create " + dir);
            }
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            fileName = "shot_" + stamp + ".csv";
            writer = new BufferedWriter(new FileWriter(new File(dir, fileName)));
            writer.write("t_ms,state,start_state,nectar_rpm,pollen_rpm,nectar_set_rpm,pollen_set_rpm,"
                    + "nectar_power,pollen_power,feed_power,battery_v,"
                    + "nectar_amps,pollen_amps,feed_amps,nectar_watts,pollen_watts,feed_watts,"
                    + "nectar_p,nectar_i,nectar_d,nectar_f,pollen_p,pollen_i,pollen_d,pollen_f\n");
            shotTime.reset();
            nectarMinFeeding = Double.MAX_VALUE;
            pollenMinFeeding = Double.MAX_VALUE;
        } catch (IOException e) {
            // Never let logging break shooting: turn it off and say why.
            writer = null;
            ENABLED = false;
            lastSummary = "logging off, error: " + e.getMessage();
        }
    }

    private void writeRow(LaunchGamePeace.State state, LaunchGamePeace.State startState) {
        double nectarRpm = Math.abs(actuators.LaunchMotor_One.GetVelocity());
        double pollenRpm = Math.abs(actuators.LaunchMotor_Two.GetVelocity());

        // Track the lowest speed while balls are going through (the dip each ball causes).
        boolean feeding = state == LaunchGamePeace.State.WAIT
                || (state == LaunchGamePeace.State.START && startState == LaunchGamePeace.State.WAIT);
        if (feeding) {
            nectarMinFeeding = Math.min(nectarMinFeeding, nectarRpm);
            pollenMinFeeding = Math.min(pollenMinFeeding, pollenRpm);
        }

        double v = battery != null ? battery.getVoltage() : Double.NaN;
        String volts = battery != null ? String.format(Locale.US, "%.2f", v) : "";

        // Current, and power = battery voltage x current.
        String electrical = ",,,,,";
        if (LOG_CURRENT) {
            double nectarA = actuators.LaunchMotor_One.GetCurrentAmps();
            double pollenA = actuators.LaunchMotor_Two.GetCurrentAmps();
            double feedA = actuators.FeedMotor.GetCurrentAmps();
            electrical = String.format(Locale.US, "%.3f,%.3f,%.3f,%s,%s,%s",
                    nectarA, pollenA, feedA, watts(v, nectarA), watts(v, pollenA), watts(v, feedA));
        }

        // PIDF the hub is using. GetVelocityPIDF() is cached, so this doesn't slow the loop.
        String pidf = pidf(actuators.LaunchMotor_One.GetVelocityPIDF()) + ","
                + pidf(actuators.LaunchMotor_Two.GetVelocityPIDF());

        String row = String.format(Locale.US, "%.0f,%s,%s,%.0f,%.0f,%.0f,%.0f,%.3f,%.3f,%.3f,%s,%s,%s\n",
                shotTime.milliseconds(),
                state,
                startState,
                nectarRpm,
                pollenRpm,
                actuators.LaunchMotor_One.GetSetpointRPM(),
                actuators.LaunchMotor_Two.GetSetpointRPM(),
                actuators.LaunchMotor_One.GetPower(),
                actuators.LaunchMotor_Two.GetPower(),
                actuators.FeedMotor.GetPower(),
                volts,
                electrical,
                pidf);
        try {
            writer.write(row);
            // Flush every row so the data is saved even if the OpMode is stopped mid-shot.
            writer.flush();
        } catch (IOException e) {
            close();
            ENABLED = false;
            lastSummary = "logging off, error: " + e.getMessage();
        }
    }

    private static String pidf(PIDFCoefficients c) {
        if (c == null) {
            return ",,,";
        }
        return num(c.p) + "," + num(c.i) + "," + num(c.d) + "," + num(c.f);
    }

    // Up to 6 significant digits, without trailing zeros (10.0000 -> 10).
    private static String num(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return "";
        }
        if (v == 0) {
            return "0";   // some Android versions don't strip the zeros from 0.00000
        }
        return new BigDecimal(String.format(Locale.US, "%.6g", v)).stripTrailingZeros().toPlainString();
    }

    private static String watts(double volts, double amps) {
        return Double.isNaN(volts) ? "" : String.format(Locale.US, "%.1f", volts * amps);
    }

    private void close() {
        if (writer == null) {
            return;
        }
        try {
            writer.close();
        } catch (IOException e) {
            // Nothing more to do; the rows were already flushed.
        }
        writer = null;
        inTail = false;
        if (nectarMinFeeding == Double.MAX_VALUE) {
            lastSummary = fileName + " (no feeding recorded)";
        } else {
            lastSummary = String.format(Locale.US, "%s  min while feeding: Nectar %.0f, Pollen %.0f RPM",
                    fileName, nectarMinFeeding, pollenMinFeeding);
        }
    }
}
