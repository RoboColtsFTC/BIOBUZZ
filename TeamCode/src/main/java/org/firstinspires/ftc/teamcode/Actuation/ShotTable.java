package org.firstinspires.ftc.teamcode.Actuation;

import com.acmerobotics.dashboard.config.Config;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.internal.system.AppUtil;
import org.firstinspires.ftc.teamcode.Perception.AprilTagData;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Shot table: picks the flywheel speeds from the camera's range to our goal.
 *
 * Fill the rows on the robot: aim at the goal until telemetry says LOCKED, read
 * "Shot range", change Nectar_Target_RPM / Pollen_Target_RPM in Dashboard until shots
 * score, then write the range and both speeds into a row. Between rows the speeds are
 * interpolated in a straight line. Closer than the first row or farther than the last,
 * the speeds stay at that row's (no guessing past what was tested).
 *
 * The range is the camera's own number. It does not have to match a tape measure, it only
 * has to repeat. Rebuild the table if the camera mount, resolution or calibration changes.
 *
 * Only readings taken with a LOCK are used: our goal seen (AprilTag.java already throws
 * out the upside-down CELL by its roll), within LOCK_BEARING_DEG of straight ahead, for
 * LOCK_LOOPS loops in a row. So turning toward the goal, driving past it, or a goal at
 * the edge of the image can't change the speed. The locked readings are averaged to steady
 * the jitter. After the lock is lost the last locked range is kept for HOLD_MS, then the
 * shooter goes back to the fixed Nectar_Target_RPM / Pollen_Target_RPM.
 *
 * Each robot keeps its rows in /sdcard/FIRST/ShotTable.csv on its Control Hub, so 15358
 * and 31124 can have their own. The file is read once when the robot app starts (the rows
 * below are used if there is no file). Tune the rows in Dashboard, then run the
 * "Save Calibration" OpMode to write them to the file.
 */
@Config
public class ShotTable {

    // false = always use the fixed RPMs (for example while building the table).
    public static boolean ENABLED = true;
    // Lock: our goal within this many degrees of straight ahead ...
    public static double LOCK_BEARING_DEG = 3;
    // ... for this many loops in a row.
    public static int LOCK_LOOPS = 3;
    // How many locked readings to average (1 to 20).
    public static int AVERAGE_FRAMES = 5;
    // Keep the last locked range this long after the lock is lost (ms).
    public static double HOLD_MS = 2000;

    public static class Row {
        public double range;       // "Shot range" from telemetry, in inches
        public double nectarRPM;
        public double pollenRPM;

        public Row(double range, double nectarRPM, double pollenRPM) {
            this.range = range;
            this.nectarRPM = nectarRPM;
            this.pollenRPM = pollenRPM;
        }
    }

    // Measured rows, in any order. A row with range 0 is not used, so the table can
    // have fewer than 5 rows. While every row is 0 the shooter uses the fixed RPMs.
    // These are the rows used when the robot has no ShotTable.csv.
    public static Row ROW_1 = new Row(0, 0, 0);
    public static Row ROW_2 = new Row(0, 0, 0);
    public static Row ROW_3 = new Row(0, 0, 0);
    public static Row ROW_4 = new Row(0, 0, 0);
    public static Row ROW_5 = new Row(0, 0, 0);

    private static final int MAX_FRAMES = 20;
    private final double[] window = new double[MAX_FRAMES];
    private int count = 0;           // locked readings in the window
    private int next = 0;            // where the next reading goes
    private int lockedLoops = 0;     // loops in a row that met the lock test
    private final ElapsedTime sinceLock = new ElapsedTime();

    // The file on the Control Hub, and what happened when it was read (shown on telemetry).
    public static final File FILE = new File(AppUtil.FIRST_FOLDER, "ShotTable.csv");
    public static String fileStatus = "not read yet";
    private static boolean loaded = false;

    public ShotTable() {
        loadOnce();
    }

    /** Call once per loop. Reads our goal's range and bearing from the AprilTag data. */
    public void update(AprilTagData tags) {
        boolean seen = tags.red
                ? tags.detectionState.isRedGoalAprilTagDetected
                : tags.detectionState.isBlueGoalAprilTagDetected;
        double bearing = tags.red ? tags.Red.Bearing : tags.Blue.Bearing;

        if (seen && Math.abs(bearing) <= LOCK_BEARING_DEG) {
            lockedLoops++;
        } else {
            lockedLoops = 0;
        }

        if (!isLocked()) {
            if (sinceLock.milliseconds() > HOLD_MS) {
                count = 0;   // lock lost too long ago: back to the fixed RPMs
            }
            return;
        }
        sinceLock.reset();

        int n = frames();
        if (next >= n) {
            next = 0;   // AVERAGE_FRAMES was lowered in Dashboard
        }
        window[next] = tags.red ? tags.Red.Range : tags.Blue.Range;
        next = (next + 1) % n;
        count = Math.min(count + 1, n);
    }

    /** True while we have a lock on our goal right now. */
    public boolean isLocked() {
        return lockedLoops >= LOCK_LOOPS;
    }

    /** True when there is a locked range to use (now, or within HOLD_MS). */
    public boolean hasRange() {
        return count > 0;
    }

    /** Average of the recent locked readings, in inches. Only meaningful when hasRange() is true. */
    public double range() {
        int n = Math.min(count, frames());
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += window[i];
        }
        return n > 0 ? sum / n : 0;
    }

    /** {nectarRPM, pollenRPM} for the locked range, or null to use the fixed RPMs. */
    public double[] speeds() {
        if (!ENABLED || !hasRange()) {
            return null;
        }
        return lookup(range());
    }

    /** {nectarRPM, pollenRPM} for a range, or null if the table has no rows. */
    public static double[] lookup(double range) {
        List<Row> rows = rows();
        if (rows.isEmpty()) {
            return null;
        }
        Row first = rows.get(0);
        if (range <= first.range) {
            return new double[] {first.nectarRPM, first.pollenRPM};
        }
        for (int i = 1; i < rows.size(); i++) {
            Row a = rows.get(i - 1);
            Row b = rows.get(i);
            if (range <= b.range) {
                // a.range < range <= b.range here, so b.range - a.range is never 0
                double f = (range - a.range) / (b.range - a.range);
                return new double[] {
                        a.nectarRPM + f * (b.nectarRPM - a.nectarRPM),
                        a.pollenRPM + f * (b.pollenRPM - a.pollenRPM)};
            }
        }
        Row last = rows.get(rows.size() - 1);
        return new double[] {last.nectarRPM, last.pollenRPM};
    }

    // The rows in use, closest first.
    private static List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        for (Row r : new Row[] {ROW_1, ROW_2, ROW_3, ROW_4, ROW_5}) {
            if (r != null && r.range > 0) {
                rows.add(r);
            }
        }
        Collections.sort(rows, (a, b) -> Double.compare(a.range, b.range));
        return rows;
    }

    /** Number of rows in use. */
    public static int rowCount() {
        return rows().size();
    }

    /**
     * Reads the rows from ShotTable.csv, once per robot app start. Later OpModes keep
     * whatever was changed in Dashboard. If the file is missing or has a bad line, the
     * rows are left as they are and fileStatus says why.
     *
     * File format: one row per line, "range, nectarRPM, pollenRPM". Lines starting with #
     * are comments. Up to 5 rows.
     */
    public static synchronized void loadOnce() {
        if (loaded) {
            return;
        }
        loaded = true;
        if (!FILE.exists()) {
            fileStatus = "no " + FILE.getName() + ", using the rows in the code";
            return;
        }
        List<double[]> read = new ArrayList<>();
        int lineNo = 0;
        try (BufferedReader in = new BufferedReader(new FileReader(FILE))) {
            String line;
            while ((line = in.readLine()) != null) {
                lineNo++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] f = line.split(",");
                if (f.length != 3) {
                    throw new IllegalArgumentException("needs 3 numbers: range, nectarRPM, pollenRPM");
                }
                read.add(new double[] {
                        Double.parseDouble(f[0].trim()),
                        Double.parseDouble(f[1].trim()),
                        Double.parseDouble(f[2].trim())});
            }
        } catch (Exception e) {
            fileStatus = FILE.getName() + " line " + lineNo + ": " + e.getMessage()
                    + ", using the rows in the code";
            return;
        }

        // Copy into the existing Row objects (Dashboard shows these same objects).
        Row[] slots = {ROW_1, ROW_2, ROW_3, ROW_4, ROW_5};
        for (int i = 0; i < slots.length; i++) {
            double[] r = i < read.size() ? read.get(i) : new double[] {0, 0, 0};
            slots[i].range = r[0];
            slots[i].nectarRPM = r[1];
            slots[i].pollenRPM = r[2];
        }
        fileStatus = "loaded " + Math.min(read.size(), slots.length) + " rows from " + FILE.getName()
                + (read.size() > slots.length ? " (only the first 5 are used)" : "");
    }

    /** Writes the rows in use (including Dashboard changes) to ShotTable.csv. */
    public static synchronized void save() throws IOException {
        List<Row> rows = rows();
        try (BufferedWriter out = new BufferedWriter(new FileWriter(FILE))) {
            out.write("# Shot table for this robot. One row per line: range, nectarRPM, pollenRPM\n");
            out.write("# range is the camera's \"Shot range\" (inches) with a LOCK on our goal.\n");
            for (Row r : rows) {
                out.write(String.format(Locale.US, "%.1f, %.0f, %.0f\n", r.range, r.nectarRPM, r.pollenRPM));
            }
        }
        fileStatus = "saved " + rows.size() + " rows to " + FILE.getName();
    }

    private static int frames() {
        return Math.max(1, Math.min(MAX_FRAMES, AVERAGE_FRAMES));
    }
}
