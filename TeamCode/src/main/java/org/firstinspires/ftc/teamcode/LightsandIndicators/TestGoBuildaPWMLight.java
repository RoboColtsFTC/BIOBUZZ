package org.firstinspires.ftc.teamcode.LightsandIndicators;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.Servo;

// Shows whether "light1" is in the robot configuration, and cycles the light's colors
// with gamepad1 D-pad up/down.
//   found = false: the configuration name or hub is wrong.
//   found = true but dark: check the wiring, connector direction, and Expansion Hub power.
@TeleOp(name="TestGoBuildaPWMLight", group="Test")
public class TestGoBuildaPWMLight extends LinearOpMode {

    @Override
    public void runOpMode() throws InterruptedException {
        Servo light = hardwareMap.tryGet(Servo.class, "light1");   // null if not in the configuration
        double[] colors = {GoBuildaPWMLight.RED, GoBuildaPWMLight.YELLOW, GoBuildaPWMLight.GREEN,
                           GoBuildaPWMLight.BLUE, GoBuildaPWMLight.WHITE};
        int i = 0;
        boolean lastUp = false, lastDown = false;

        telemetry.addData("light1 found", light != null);
        telemetry.update();
        waitForStart();

        while (opModeIsActive()) {
            if (gamepad1.dpad_up && !lastUp)     i = (i + 1) % colors.length;
            if (gamepad1.dpad_down && !lastDown) i = (i + colors.length - 1) % colors.length;
            lastUp = gamepad1.dpad_up;
            lastDown = gamepad1.dpad_down;

            if (light != null) light.setPosition(colors[i]);
            telemetry.addData("light1 found", light != null);
            telemetry.addData("Position", colors[i]);
            telemetry.update();
        }
    }
}
