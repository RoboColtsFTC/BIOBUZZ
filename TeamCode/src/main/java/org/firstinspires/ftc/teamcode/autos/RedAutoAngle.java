package org.firstinspires.ftc.teamcode.autos;

import com.acmerobotics.roadrunner.Pose2d;
import com.acmerobotics.roadrunner.TranslationalVelConstraint;
import com.acmerobotics.roadrunner.Vector2d;
import com.acmerobotics.roadrunner.ftc.Actions;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;

import org.firstinspires.ftc.teamcode.Robot;
import org.firstinspires.ftc.teamcode.drivetrain.MecanumDrive;

@Autonomous(name="RedAutoAngle", group="Robot")
public final class RedAutoAngle extends LinearOpMode {
    @Override
    public void runOpMode() throws InterruptedException {
        Pose2d beginPose = new Pose2d(0, 0, Math.toRadians(0));
        MecanumDrive drive = new MecanumDrive(hardwareMap, beginPose);
        // orientation for robot is intake in front (shooter in back)
        // left wheels aline with front wall and left side of 3rd square from left
        Robot robot = new Robot(this,true);

        waitForStart();
        /* -------------------------------------------------------------------------------------- */
        // beginPose = new Pose2d(0, 0, Math.toRadians(0));
        drive.localizer.setPose(beginPose);
        Actions.runBlocking(drive.actionBuilder(beginPose)
                .strafeToLinearHeading(new Vector2d(0,-7), Math.toRadians(-25.0))
                .stopAndAdd(robot.actuatorcontrol.launchgamepeace.Launch_Auto())
                .strafeToLinearHeading(new Vector2d(0,0), Math.toRadians(0))
                .stopAndAdd(robot.actuatorcontrol.intake.Intake_auto()) // intake on
                .strafeToLinearHeading(new Vector2d(24,0), Math.toRadians(0), new TranslationalVelConstraint(15.0))
                .waitSeconds(.3)
                .strafeToLinearHeading(new Vector2d(8,0), Math.toRadians(0))
                .strafeToLinearHeading(new Vector2d(10,-110), Math.toRadians(180.0))
                .strafeToLinearHeading(new Vector2d(-25,-110), Math.toRadians(180.0))
                .stopAndAdd(robot.actuatorcontrol.intake.Intake_auto_Stop()) // intake off
                .strafeToLinearHeading(new Vector2d(-25,-124), Math.toRadians(175.0))
                .stopAndAdd(robot.actuatorcontrol.launchgamepeace.Launch_Auto())
                .strafeToLinearHeading(new Vector2d(-25,-110), Math.toRadians(180.0))
                .strafeToLinearHeading(new Vector2d(25,-110), Math.toRadians(180.0))

                .build());

    }
}
//.afterTime(0, robot.actuatorcontrol.launchgamepeace.Launch_Auto())