package org.firstinspires.ftc.teamcode.Actuation.Actuators;

import com.qualcomm.robotcore.hardware.HardwareMap;

public class DualAngleServo {

    public ThreePositionServo  angleservo_Left, angleservo_Right;

    public DualAngleServo(HardwareMap hardwareMap, String ServoName_Left,String ServoName_Right,double Initial_First,double Initial_Second, double Initial_Third,double MaxAngle,double offset1, double offset2){

        this.angleservo_Left= new ThreePositionServo(hardwareMap,ServoName_Left,Initial_First,Initial_Second,Initial_Third,MaxAngle,offset1);
        this.angleservo_Right= new ThreePositionServo(hardwareMap,ServoName_Right,MaxAngle-Initial_First,MaxAngle-Initial_Second,MaxAngle-Initial_Third,MaxAngle,offset2);


    }

    public void SetFirstPosition(){
        angleservo_Left.setPosition(1);
        angleservo_Right.setPosition(1);
    }

    public void SetSecondPosition(){
        angleservo_Left.setPosition(2);
        angleservo_Right.setPosition(2);

    }

    public void SetThirdPosition(){
        angleservo_Left.setPosition(3);
        angleservo_Right.setPosition(3);

    }
}
