package org.firstinspires.ftc.teamcode.Actuation;

import androidx.annotation.NonNull;

import com.acmerobotics.dashboard.telemetry.TelemetryPacket;
import com.acmerobotics.roadrunner.Action;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;

import org.firstinspires.ftc.teamcode.Actuation.TestCode.TestDualAngleServo;

public class FlowerRamp {
    public ActuatorControl.Actuators actuators;
    public LinearOpMode opmode;
    public LaunchGamePeace launchgamepeace;
    public ActuatorControl.Params param;
    private boolean x_debounce = false;
    private boolean y_debounce = false;
    private boolean b_debounce = false;

    public enum State {
        starting,
        up,
        down
    }

    public State state = State.up;


    // Constructor
    public FlowerRamp(LinearOpMode opmode, ActuatorControl.Actuators actuators, LaunchGamePeace launchgamepeace, ActuatorControl.Params param) {
        this.opmode = opmode;
        this.actuators = actuators;
        this.launchgamepeace = launchgamepeace;
        this.param = param;
    }


    public Action RampUp() {
        return new Action() {
            private boolean initialized = false;

            @Override
            public boolean run(@NonNull TelemetryPacket telemetryPacket) {
                if (!initialized) {
                    state = State.up;
                }
                return dualApposingServoAngleControl();
            }
        };
    }

    public Action RampDown() {
        return new Action() {
            private boolean initialized = false;

            @Override
            public boolean run(@NonNull TelemetryPacket telemetryPacket) {
                if (!initialized) {
                    state = State.down;
                }
                return dualApposingServoAngleControl();
            }
        };
    }


    //Method to be called during every loop
    public void run() {
        dualApposingServoAngleControl();
    }

    public boolean dualApposingServoAngleControl() {
        if (opmode.gamepad2.b & !b_debounce) {

            state = State.starting;

        }

        if (opmode.gamepad2.x & !x_debounce) {

            state = State.up;

        }

        if (opmode.gamepad2.y & !y_debounce) {

            state = State.down;

        }

        x_debounce = opmode.gamepad2.x;
        y_debounce = opmode.gamepad2.y;
        b_debounce = opmode.gamepad2.b;
        switch (state) {
            case starting:
                actuators.FlowerRamp.SetFirstPosition();
                return true;
            case up:
                actuators.FlowerRamp.SetSecondPosition();
                return true;
            case down:
                actuators.FlowerRamp.SetThirdPosition();
                return true;
            default:
                return true;

        }


    }
}



