package org.firstinspires.ftc.teamcode.Actuation;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;

public class FlowerRamp {
    public ActuatorControl.Actuators actuators;
    public LinearOpMode opmode;
    public LaunchGamePeace launchgamepeace;
    public ActuatorControl.Params param;
    private boolean x_debounce = false;
    private boolean y_debounce =false;


    // Constructor
    public FlowerRamp(LinearOpMode opmode, ActuatorControl.Actuators actuators, LaunchGamePeace launchgamepeace, ActuatorControl.Params param) {
        this.opmode = opmode;
        this.actuators = actuators;
        this.launchgamepeace=launchgamepeace;
        this.param=param;
    }

    public enum State{
        up,
        down
    }
    public State state=State.up;
    //Method to be called during every loop
    public void run() {
        dualApposingServoAngleControl();
    }

    public void dualApposingServoAngleControl(){


        if(opmode.gamepad2.x & !x_debounce){

            state=State.up;

        }

        if(opmode.gamepad2.y & !y_debounce){

            state=State.down;

        }

        x_debounce=opmode.gamepad2.x;
        y_debounce=opmode.gamepad2.y;

        switch(state) {

            case up:
                actuators.FlowerRamp.SetFirstPosition();
                break;
            case down:
                actuators.FlowerRamp.SetSecondPosition();
                break;

        }
        }


    }



