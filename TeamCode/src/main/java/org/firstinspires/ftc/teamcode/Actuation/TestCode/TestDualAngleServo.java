package org.firstinspires.ftc.teamcode.Actuation.TestCode;

import static org.firstinspires.ftc.teamcode.Actuation.ActuatorControl.param;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.HardwareMap;

import org.firstinspires.ftc.teamcode.Actuation.ActuatorControl;
import org.firstinspires.ftc.teamcode.Actuation.Actuators.DualAngleServo;
import org.firstinspires.ftc.teamcode.Actuation.FlowerRamp;

@TeleOp(name="TestDualAngleServo", group="Test")
public class TestDualAngleServo extends LinearOpMode {
    private boolean x_debounce = false;
    private boolean y_debounce =false;
    public DualAngleServo dualangleservo;

    public enum State{
        up,
        down
    }

    public static class Params{

        public double First=0;
        public double Second=20;
        public double MaxAngle=300;

    }
    public static Params param;
    public State state= State.up;

    public void runOpMode() throws InterruptedException {

        dualangleservo= new DualAngleServo(hardwareMap,"FlowerRamp_Left","FlowerRamp_Right",param.First,param.Second,param.MaxAngle);


        while (opModeIsActive()) {
            dualApposingServoAngleControl();

        }
    }






    public void dualApposingServoAngleControl(){


        if(gamepad2.x & !x_debounce){

            state= State.up;

        }

        if(gamepad2.y & !y_debounce){

            state= State.down;

        }

        x_debounce=gamepad2.x;
        y_debounce=gamepad2.y;

        switch(state) {

            case up:
                dualangleservo.SetFirstPosition();
                break;
            case down:
                dualangleservo.SetSecondPosition();
                break;

        }
    }




}
