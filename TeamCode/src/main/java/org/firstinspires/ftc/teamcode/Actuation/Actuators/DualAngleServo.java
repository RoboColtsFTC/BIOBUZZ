package org.firstinspires.ftc.teamcode.Actuation.Actuators;

import com.qualcomm.robotcore.hardware.HardwareMap;

public class DualAngleServo {

    public AngleServo angleservo_Left, angleservo_Right;

    public DualAngleServo(HardwareMap hardwareMap, String ServoName_Left,String ServoName_Right,double Initial_First,double Initial_Second, double MaxAngle){

        this.angleservo_Left= new AngleServo(hardwareMap,ServoName_Left,Initial_First,Initial_Second,MaxAngle);
        this.angleservo_Right= new AngleServo(hardwareMap,ServoName_Right,MaxAngle-Initial_First,MaxAngle-Initial_Second,MaxAngle);


    }

    public void SetFirstPosition(){
        angleservo_Left.SetFirst();
        angleservo_Right.SetFirst();
    }

    public void SetSecondPosition(){
        angleservo_Left.SetSecond();
        angleservo_Right.SetSecond();

    }
}
