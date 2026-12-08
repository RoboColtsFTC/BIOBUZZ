package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import org.firstinspires.ftc.teamcode.Actuation.ShotTable;
import org.firstinspires.ftc.teamcode.Perception.AprilTag;

import java.io.IOException;

/**
 * Saves this robot's calibration to files on its Control Hub:
 *   /sdcard/FIRST/ShotTable.csv          shot table rows
 *   /sdcard/FIRST/CameraCalibration.txt  camera lens calibration
 *
 * Tune in FTC Dashboard (ShotTable > ROW_1..ROW_5, AprilTag > LENS_..), then run this
 * OpMode and press START. The robot reads the files each time the robot app starts, so
 * the values survive a restart, and each robot keeps its own.
 */
@TeleOp(name = "Save Calibration", group = "Calibration")
public class SaveCalibration extends LinearOpMode {

    @Override
    public void runOpMode() {
        // Read the files first (only happens once per app start), so saving can never
        // replace a file with the numbers in the code before the file was read.
        ShotTable.loadOnce();
        AprilTag.loadCalibrationOnce();

        telemetry.addLine("Press START to save this robot's calibration.");
        telemetry.addData("Shot table", "%d rows -> %s", ShotTable.rowCount(), ShotTable.FILE.getPath());
        for (ShotTable.Row r : new ShotTable.Row[] {
                ShotTable.ROW_1, ShotTable.ROW_2, ShotTable.ROW_3, ShotTable.ROW_4, ShotTable.ROW_5}) {
            if (r.range > 0) {
                telemetry.addLine(String.format("   %.1f in: Nectar %.0f, Pollen %.0f RPM",
                        r.range, r.nectarRPM, r.pollenRPM));
            }
        }
        telemetry.addData("Camera", "fx %.3f fy %.3f cx %.3f cy %.3f -> %s",
                AprilTag.LENS_FX, AprilTag.LENS_FY, AprilTag.LENS_CX, AprilTag.LENS_CY,
                AprilTag.CALIBRATION_FILE.getPath());
        telemetry.update();

        waitForStart();
        if (isStopRequested()) {
            return;
        }

        String shot;
        try {
            ShotTable.save();
            shot = ShotTable.fileStatus;
        } catch (IOException e) {
            shot = "FAILED: " + e.getMessage();
        }
        String camera;
        try {
            AprilTag.saveCalibration();
            camera = AprilTag.calibrationStatus;
        } catch (IOException e) {
            camera = "FAILED: " + e.getMessage();
        }

        telemetry.addData("Shot table", shot);
        telemetry.addData("Camera", camera);
        telemetry.addLine("Done. Press STOP.");
        telemetry.update();
        while (opModeIsActive()) {
            idle();
        }
    }
}
