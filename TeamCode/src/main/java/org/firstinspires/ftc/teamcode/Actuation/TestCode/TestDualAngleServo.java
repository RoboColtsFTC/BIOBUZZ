package org.firstinspires.ftc.teamcode.Actuation.TestCode;

import com.acmerobotics.dashboard.config.Config;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import org.firstinspires.ftc.teamcode.Actuation.Actuators.DualAngleServo;
@Config
@TeleOp(name="TestDualAngleServo", group="Test")
public class TestDualAngleServo extends LinearOpMode {
    private boolean x_debounce = false;
    private boolean y_debounce =false;
    private boolean b_debounce=false;
    public DualAngleServo dualangleservo;

    public enum State{
        starting,
        up,
        down
    }

    public static class Params{

        public double First=30;
        public double Second=50;
        public double Third=50+120;
        public double MaxAngle=300;
        public double Offset1=60;
        public double Offset2=-10;


    }
    public static Params param = new Params();
    public State state= State.up;

    public void runOpMode() throws InterruptedException {

        dualangleservo= new DualAngleServo(hardwareMap,"FlowerRamp_Left","FlowerRamp_Right",param.First,param.Second,param.Third,param.MaxAngle,param.Offset1,param.Offset2);

        waitForStart();

        while (opModeIsActive()) {
            dualApposingServoAngleControl();

        }
    }






    public void dualApposingServoAngleControl(){
        if(gamepad2.b& !b_debounce){

            state= State.starting;

        }

        if(gamepad2.x & !x_debounce){

            state= State.up;

        }

        if(gamepad2.y & !y_debounce){

            state= State.down;

        }

        x_debounce=gamepad2.x;
        y_debounce=gamepad2.y;
        b_debounce=gamepad2.b;
        switch(state) {
            case starting:
                dualangleservo.SetFirstPosition();
                break;
            case up:
                dualangleservo.SetSecondPosition();
                break;
            case down:
                dualangleservo.SetThirdPosition();
                break;

        }
    }




}
