package org.firstinspires.ftc.teamcode.Perception;


import android.util.Size;


import com.acmerobotics.dashboard.FtcDashboard;
import com.acmerobotics.dashboard.config.Config;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;

import org.firstinspires.ftc.robotcore.external.hardware.camera.WebcamName;
import org.firstinspires.ftc.robotcore.external.hardware.camera.controls.ExposureControl;
import org.firstinspires.ftc.robotcore.external.hardware.camera.controls.GainControl;
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;
import org.firstinspires.ftc.robotcore.external.navigation.Position;
import org.firstinspires.ftc.robotcore.external.navigation.YawPitchRollAngles;
import org.firstinspires.ftc.robotcore.internal.system.AppUtil;
import org.firstinspires.ftc.vision.VisionPortal;
import org.firstinspires.ftc.vision.apriltag.AprilTagClusterDetection;
import org.firstinspires.ftc.vision.apriltag.AprilTagDetection;
import org.firstinspires.ftc.vision.apriltag.AprilTagGameDatabase;
import org.firstinspires.ftc.vision.apriltag.AprilTagProcessor;
import org.firstinspires.ftc.vision.apriltag.AprilTagSingleDetection;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

@Config
public class AprilTag {
    private LinearOpMode opMode;
    private AprilTagProcessor aprilTag;
    private final Position cameraPosition = new Position(DistanceUnit.INCH,
            0, 0, 0, 0);
    private final YawPitchRollAngles cameraOrientation = new YawPitchRollAngles(AngleUnit.DEGREES,
            0, 0, 0, 0);
    private AprilTagData Data;
    private VisionPortal visionPortal;

    // ---------------- Camera exposure settings ----------------
    // Why: with auto exposure the camera picks a long exposure indoors, so the
    // picture blurs when the robot turns and AprilTags stop being detected.
    // A short manual exposure keeps the tags sharp; gain brightens the picture back up.
    //
    // MANUAL_EXPOSURE: true = use EXPOSURE_MS and GAIN below.
    //                  false = camera's own auto exposure (for comparison).
    //
    // EXPOSURE_MS: how long each picture is exposed, in milliseconds.
    //   Lower  = sharper while moving, but darker.
    //   Higher = brighter, but blurs when the robot turns.
    //   Our Arducam OV9281 accepts 1 to 500 here; keep it under about 8
    //   (the camera runs 120 frames/sec, about 8 ms per frame).
    //
    // GAIN: brightness boost (like ISO on a phone camera).
    //   Higher = brighter, but a grainier picture.
    //   Lower  = cleaner picture, but darker.
    //   Raise GAIN to make up for a low EXPOSURE_MS. Range is 0 to 100.
    //
    // How to tune (FTC Dashboard, Configuration > AprilTag):
    //   1. Run a TeleOp and press PLAY (settings are applied after start).
    //   2. Hold the robot still with a CELL in view.
    //   3. Lower EXPOSURE_MS until detection starts to drop out,
    //      then raise GAIN until it is reliable again.
    //   4. Turn the robot and check "Aim RED/BLUE" stays SEEN.
    //   5. Pick an EXPOSURE_MS 1 to 2 ms above where it failed (venues are
    //      brighter than our room, but leave margin).
    //   6. Dashboard changes are lost on restart: type the final
    //      numbers in below and commit them.
    public static boolean MANUAL_EXPOSURE = true;
    public static int EXPOSURE_MS = 3;   // tuned at school 2026-11-05
    public static int GAIN = 100;

    // ---------------- Camera calibration (lens intrinsics) ----------------
    // The lens calibration only fits one resolution, so the camera runs at
    // CAMERA_WIDTH x CAMERA_HEIGHT and the calibration must be for that size.
    // Each robot keeps its own in /sdcard/FIRST/CameraCalibration.txt on its Control Hub.
    // The file is read once when the robot app starts. The numbers below are used when
    // there is no file, or when the file is for a different resolution or has a mistake.
    // Changes (file or Dashboard) take effect at the next INIT. Run the "Save Calibration"
    // OpMode to write the numbers in use to the file, then edit the file if needed.
    public static final int CAMERA_WIDTH = 640;
    public static final int CAMERA_HEIGHT = 480;
    public static double LENS_FX = 543.913;
    public static double LENS_FY = 543.913;
    public static double LENS_CX = 321.431;
    public static double LENS_CY = 223.814;
    public static final File CALIBRATION_FILE = new File(AppUtil.FIRST_FOLDER, "CameraCalibration.txt");
    // What happened when the file was read (shown on telemetry).
    public static String calibrationStatus = "not read yet";
    private static boolean calibrationLoaded = false;

    // ---------------- Camera mount (aim from the shooter, not the camera) ----------------
    // The camera is not where the shooter is, so the camera's own range and bearing would
    // aim the camera at the goal instead of the shooter. These say where the camera sits
    // compared to the shooter exit, and ProcessDetections converts every detection to
    // range and bearing as seen from the shooter. Aim light, auto-aim and the shot table
    // all use the converted numbers.
    //   CAMERA_RIGHT_OF_SHOOTER_IN: inches the lens is right of the shooter (left = negative).
    //   CAMERA_AHEAD_OF_SHOOTER_IN: inches the lens is in front of the shooter (behind = negative).
    //   CAMERA_PITCH_DEG: how far the camera is tilted up from level (down = negative).
    //     The camera measures distance along its tilted view, so this turns it back into
    //     distance along the floor.
    // Measured on the robot 2026-12-03: camera 6.5 in right of the shooter, even front to
    // back, tilted up about 45 deg.
    public static double CAMERA_RIGHT_OF_SHOOTER_IN = 6.5;
    public static double CAMERA_AHEAD_OF_SHOOTER_IN = 0;
    public static double CAMERA_PITCH_DEG = 45;

    // ---------------- Detection filter settings ----------------
    // MAX_ROLL_DEG: clusters whose roll is bigger than this (either direction)
    //   are ignored. This is how we aim at the upright CELL: it reads about 0 deg,
    //   and the upside-down CELL reads about +/-180 deg. Keep it at 90. Raising it
    //   to 180 would let the upside-down CELL through. If the upright CELL shows
    //   "REJECTED (roll)", check the camera mount (cameraOrientation) instead.
    public static double MAX_ROLL_DEG = 90;

    // SHOW_REJECTED: true = print every detection that gets thrown away and why.
    //   Leave on while debugging, turn off for matches to keep telemetry short.
    public static boolean SHOW_REJECTED = true;

    // What was last sent to the camera, so we only send changes.
    private boolean appliedManual = false;
    private int appliedExposureMs = -1;
    private int appliedGain = -1;
    private boolean autoRestored = false;

    public static class DetectionState {
        public boolean isRedGoalAprilTagDetected = false;
        public boolean isBlueGoalAprilTagDetected = false;
        public boolean isAnyTagDetected = false;

        public void ResetStates(){

            this.isRedGoalAprilTagDetected = false;
            this.isBlueGoalAprilTagDetected = false;
            this.isAnyTagDetected = false;

        }
    }

    public static DetectionState  detectionState = new DetectionState();
    public AprilTag(LinearOpMode opMode, AprilTagData Data) {
        this.opMode = opMode;
        this.Data = Data;
        initAprilTag();
    }

    public void run() {
        if (MANUAL_EXPOSURE) {
            UpdateCameraExposure();
        } else {
            RestoreAutoExposure();
        }
        ProcessAprilTags();
        // Push telemetry to the Driver Station.
        //opMode.telemetry.update();

    }


    private void initAprilTag() {

        loadCalibrationOnce();

        // Create the AprilTag processor.
        aprilTag = new AprilTagProcessor.Builder()

                // The following default settings are available to un-comment and edit as needed.
                .setDrawAxes(false)
                //.setDrawCubeProjection(false)
                .setDrawTagOutline(true)
                //.setTagFamily(AprilTagProcessor.TagFamily.TAG_36h11)
                .setTagLibrary(AprilTagGameDatabase.getCurrentGameTagLibrary())
                .setOutputUnits(DistanceUnit.INCH, AngleUnit.DEGREES)
                .setCameraPose(cameraPosition, cameraOrientation)

                // == CAMERA CALIBRATION ==
                // If you do not manually specify calibration parameters, the SDK will attempt
                // to load a predefined calibration for your camera.
                //      **************** Camera Calibration results *************************
                //      Image Resolution: 640 x 480 pixels
                //      /*  Focals (pixels) - Fx: 543.913 Fy: 543.913
                //        Optical center - Cx: 321.431 Cy: 223.814
                //        Radial distortion (Brown's Model)
                //        K1: 0.0457029 K2: -0.10388 K3: 0.0854565
                //        P1: -0.00442754 P2: 0.00173836
                //        Skew: 0*/

                // Numbers from CameraCalibration.txt, or LENS_FX.. above (see loadCalibrationOnce)
                .setLensIntrinsics(LENS_FX, LENS_FY, LENS_CX, LENS_CY)


//                // Camera calabiration for Image Resolution: 1280 x 800
//                //        Focals (pixels) - Fx: 502.204 Fy: 502.204
//                //        Optical center - Cx: 672.761 Cy: 428.515
//                //        Radial distortion (Brown's Model)
//                //        K1: 0.181964 K2: -0.201197 K3: 0.0491265
//                //        P1: 0.000703624 P2: -0.000354538
//                //        Skew: 0
//                //          Mean Square Reprojection Error: 0.413669 pixels
//
                //           .setLensIntrinsics(502.204, 502.204, 672.7611, 428.515)
                .build();

        // Adjust Image Decimation to trade-off detection-range for detection-rate.
        // eg: Some typical detection data using a Logitech C920 WebCam
        // Decimation = 1 ..  Detect 2" Tag from 10 feet away at 10 Frames per second
        // Decimation = 2 ..  Detect 2" Tag from 6  feet away at 22 Frames per second
        // Decimation = 3 ..  Detect 2" Tag from 4  feet away at 30 Frames Per Second (default)
        // Decimation = 3 ..  Detect 5" Tag from 10 feet away at 30 Frames Per Second (default)
        // Note: Decimation can be changed on-the-fly to adapt during a match.
        //aprilTag.setDecimation(3);


        // Create the vision portal by using a builder.
        visionPortal = new VisionPortal.Builder()
                .setCamera(opMode.hardwareMap.get(WebcamName.class, "Webcam 1")) // Get camera from hardware map
                //    .setCameraResolution(new Size(1280, 800))
                //.setCameraResolution(new Size(800, 600))
                .setCameraResolution(new Size(CAMERA_WIDTH, CAMERA_HEIGHT)) // must match the calibration
                .setStreamFormat(VisionPortal.StreamFormat.MJPEG) // Set stream format to MJPEG for higher FPS

                //.enableLiveView(true) // Enable live view on Robot Controller screen
                //.setAutoStopLiveView(true) // Automatically stop live view when OpMode is stopped
                .addProcessor(aprilTag)    // Set and enable the processor.
                .build(); // Build the VisionPortal

        //FtcDashboard.getInstance().startCameraStream(visionPortal, 0);
    }   // end method initAprilTag()

    // Sends exposure and gain to the camera once it is streaming,
    // and again whenever the values are changed in Dashboard.
    private void UpdateCameraExposure() {
        if (visionPortal.getCameraState() != VisionPortal.CameraState.STREAMING) {
            return;   // camera still starting up; try again next loop
        }
        if (appliedManual
                && EXPOSURE_MS == appliedExposureMs
                && GAIN == appliedGain) {
            return;   // nothing changed
        }

        ExposureControl exposureControl = visionPortal.getCameraControl(ExposureControl.class);
        GainControl gainControl = visionPortal.getCameraControl(GainControl.class);

        if (exposureControl.getMode() != ExposureControl.Mode.Manual) {
            exposureControl.setMode(ExposureControl.Mode.Manual);
            opMode.sleep(50);   // give the camera time to switch modes
        }
        // Keep the values inside what this camera supports.
        long minMs = exposureControl.getMinExposure(TimeUnit.MILLISECONDS) + 1;
        long maxMs = exposureControl.getMaxExposure(TimeUnit.MILLISECONDS);
        long ms = Math.max(minMs, Math.min(maxMs, EXPOSURE_MS));
        exposureControl.setExposure(ms, TimeUnit.MILLISECONDS);

        if (gainControl != null) {
            int gain = Math.max(gainControl.getMinGain(), Math.min(gainControl.getMaxGain(), GAIN));
            gainControl.setGain(gain);
        }

        appliedManual = true;
        autoRestored = false;
        appliedExposureMs = EXPOSURE_MS;
        appliedGain = GAIN;
    }

    // Puts the camera back on auto exposure if we had switched it to manual.
    // The webcam can remember manual mode, so we switch it back on purpose.
    private void RestoreAutoExposure() {
        if (autoRestored
                || visionPortal.getCameraState() != VisionPortal.CameraState.STREAMING) {
            return;   // already done, or camera still starting up
        }
        ExposureControl exposureControl = visionPortal.getCameraControl(ExposureControl.class);
        if (exposureControl.getMode() != ExposureControl.Mode.Auto) {
            exposureControl.setMode(ExposureControl.Mode.Auto);
        }
        appliedManual = false;
        autoRestored = true;
    }

    // Process Detections and storing in AprilTagData to be used with other classes
    private void ProcessDetections(AprilTagDetection detection, AprilTagData Data) {
        // Only clusters (groups of tags defined in the game tag library) are used for aiming.
        if (!(detection instanceof AprilTagClusterDetection)) {
            if (SHOW_REJECTED && detection instanceof AprilTagSingleDetection) {
                opMode.telemetry.addData("REJECTED (not a cluster)", "tag ID %d",
                        ((AprilTagSingleDetection) detection).id);
            }
            return;
        }
        AprilTagClusterDetection cell = (AprilTagClusterDetection) detection;

        // No name means the tag library has no info for it; no pose means the SDK
        // could not work out range/bearing. Either way we cannot aim with it.
        if (cell.metadata == null || cell.metadata.name == null) {
            if (SHOW_REJECTED) opMode.telemetry.addLine("REJECTED (no metadata name)");
            return;
        }
        if (cell.ftcPose == null) {
            if (SHOW_REJECTED) opMode.telemetry.addData("REJECTED (no pose)", cell.metadata.name);
            return;
        }

        if (Math.abs(cell.ftcPose.roll) > MAX_ROLL_DEG) {
            if (SHOW_REJECTED) {
                opMode.telemetry.addData("REJECTED (roll)", "%s roll=%.0f deg (limit %.0f)",
                        cell.metadata.name, cell.ftcPose.roll, MAX_ROLL_DEG);
            }
            return;
        }

        // Range and bearing as seen from the shooter (see the camera mount settings).
        // ftcPose is relative to the camera: x = right, y = out of the lens, z = up.
        // First un-tilt the camera to get inches ahead along the floor, then move from
        // the camera to the shooter.
        double pitch = Math.toRadians(CAMERA_PITCH_DEG);
        double ahead = cell.ftcPose.y * Math.cos(pitch) - cell.ftcPose.z * Math.sin(pitch)
                + CAMERA_AHEAD_OF_SHOOTER_IN;
        double right = cell.ftcPose.x + CAMERA_RIGHT_OF_SHOOTER_IN;
        double range = Math.hypot(right, ahead);                       // inches along the floor
        double bearing = Math.toDegrees(Math.atan2(-right, ahead));    // + = goal to the left

        // Case-insensitive so "RED", "Red Goal", "red_goal" all match.
        String name = cell.metadata.name.trim().toUpperCase(Locale.US);

        if (name.startsWith("BLUE")) {
            if (!detectionState.isBlueGoalAprilTagDetected || range < Data.Blue.Range) {
                Data.SetBlue(range, bearing);
                opMode.telemetry.addData("Blue Range", "%5.1f inches", Data.Blue.Range);
                opMode.telemetry.addData("Blue Bearing", "%3.0f degrees", Data.Blue.Bearing);
                detectionState.isBlueGoalAprilTagDetected = true;
            }
        } else if (name.startsWith("RED")) {
            if (!detectionState.isRedGoalAprilTagDetected || range < Data.Red.Range) {
                Data.SetRed(range, bearing);
                opMode.telemetry.addData("Red Range", "%5.1f inches", Data.Red.Range);
                opMode.telemetry.addData("Red Bearing", "%3.0f degrees", Data.Red.Bearing);
                detectionState.isRedGoalAprilTagDetected = true;
            }
        } else if (SHOW_REJECTED) {
            opMode.telemetry.addData("REJECTED (name)", "\"%s\" doesn't start with RED or BLUE",
                    cell.metadata.name);
        }
    }

    private void ProcessAprilTags() {
        List<AprilTagDetection> currentDetections = aprilTag.getDetections();
        opMode.telemetry.addData("# AprilTags Detected...", currentDetections.size());
        opMode.telemetry.addData("Camera", "%s, exposure %d ms, gain %d",
                MANUAL_EXPOSURE ? "MANUAL" : "AUTO", EXPOSURE_MS, GAIN);
        opMode.telemetry.addData("Camera calibration", calibrationStatus);

        detectionState.ResetStates();
        detectionState.isAnyTagDetected = !currentDetections.isEmpty();

        for (AprilTagDetection detection : currentDetections) {
            ProcessDetections(detection, Data);
            telemetryAprilTag(detection);
        }

        if (!detectionState.isRedGoalAprilTagDetected){
            Data.SetRed(Data.Red.Range, 0);
        }
        if(!detectionState.isBlueGoalAprilTagDetected) {
            Data.SetBlue(Data.Blue.Range, 0);
        }
        // Show exactly what the drivetrain will steer by.
        opMode.telemetry.addData("Aim RED", "%s bearing %3.1f deg",
                detectionState.isRedGoalAprilTagDetected ? "SEEN" : "NONE", Data.Red.Bearing);
        opMode.telemetry.addData("Aim BLUE", "%s bearing %3.1f deg",
                detectionState.isBlueGoalAprilTagDetected ? "SEEN" : "NONE", Data.Blue.Bearing);
        opMode.telemetry.addData("FPS", "%.1f", visionPortal.getFps());

        Data.detectionState = detectionState;
    }

    /**
     * Reads CameraCalibration.txt, once per robot app start. Later OpModes keep whatever
     * was changed in Dashboard. If the file is missing, is for another resolution, or has
     * a mistake, the numbers in the code are used and calibrationStatus says why.
     *
     * File format (lines starting with # are comments):
     *   width=640
     *   height=480
     *   fx=543.913
     *   fy=543.913
     *   cx=321.431
     *   cy=223.814
     */
    public static synchronized void loadCalibrationOnce() {
        if (calibrationLoaded) {
            return;
        }
        calibrationLoaded = true;
        String name = CALIBRATION_FILE.getName();
        if (!CALIBRATION_FILE.exists()) {
            calibrationStatus = "no " + name + ", using the numbers in the code";
            return;
        }
        Properties p = new Properties();
        try (FileReader in = new FileReader(CALIBRATION_FILE)) {
            p.load(in);
            int width = (int) number(p, "width");
            int height = (int) number(p, "height");
            if (width != CAMERA_WIDTH || height != CAMERA_HEIGHT) {
                calibrationStatus = String.format(Locale.US,
                        "%s is for %dx%d but the camera runs at %dx%d, using the numbers in the code",
                        name, width, height, CAMERA_WIDTH, CAMERA_HEIGHT);
                return;
            }
            // Read all four before using any, so a mistake can't leave a mix.
            double fx = number(p, "fx");
            double fy = number(p, "fy");
            double cx = number(p, "cx");
            double cy = number(p, "cy");
            LENS_FX = fx;
            LENS_FY = fy;
            LENS_CX = cx;
            LENS_CY = cy;
            calibrationStatus = String.format(Locale.US, "loaded from %s (fx %.1f, cx %.1f, cy %.1f)",
                    name, fx, cx, cy);
        } catch (Exception e) {
            calibrationStatus = name + ": " + e.getMessage() + ", using the numbers in the code";
        }
    }

    /** Writes the calibration in use (including Dashboard changes) to CameraCalibration.txt. */
    public static synchronized void saveCalibration() throws IOException {
        try (BufferedWriter out = new BufferedWriter(new FileWriter(CALIBRATION_FILE))) {
            out.write("# Lens calibration for Webcam 1 on this robot.\n");
            out.write("# width and height must match the camera resolution in AprilTag.java.\n");
            out.write("width=" + CAMERA_WIDTH + "\n");
            out.write("height=" + CAMERA_HEIGHT + "\n");
            out.write("fx=" + LENS_FX + "\n");
            out.write("fy=" + LENS_FY + "\n");
            out.write("cx=" + LENS_CX + "\n");
            out.write("cy=" + LENS_CY + "\n");
        }
        calibrationStatus = "saved to " + CALIBRATION_FILE.getName();
    }

    private static double number(Properties p, String key) {
        String value = p.getProperty(key);
        if (value == null) {
            throw new IllegalArgumentException("missing " + key + "=");
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + "=" + value.trim() + " is not a number");
        }
    }

    // function that displays telemetry on the drivers station
    private void telemetryAprilTag (AprilTagDetection detection) {
        if (detection instanceof AprilTagClusterDetection) {
            AprilTagClusterDetection cell = (AprilTagClusterDetection) detection;
            String name = (cell.metadata != null) ? cell.metadata.name : "(no name)";
            opMode.telemetry.addLine(String.format(Locale.US, "\n==== %s (%d%% of tags seen)",
                    name, cell.percentClusterFound));
            if (cell.ftcPose != null) {
                opMode.telemetry.addData("Range", "%5.1f inches", cell.ftcPose.range);
                opMode.telemetry.addData("Bearing", "%3.0f degrees", cell.ftcPose.bearing);
                opMode.telemetry.addData("Roll", "%3.0f degrees", cell.ftcPose.roll);
            }
        } else if (detection instanceof AprilTagSingleDetection) {
            AprilTagSingleDetection tag = (AprilTagSingleDetection) detection;
            opMode.telemetry.addLine(String.format(Locale.US, "\n==== (ID %d) not part of a cluster", tag.id));
            opMode.telemetry.addLine(String.format(Locale.US, "Center %6.0f %6.0f    (pixels)",
                    tag.center.x, tag.center.y));
        }
    }
}// end aprilTag class