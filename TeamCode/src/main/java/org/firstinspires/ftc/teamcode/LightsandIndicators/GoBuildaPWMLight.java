package org.firstinspires.ftc.teamcode.LightsandIndicators;

import static org.firstinspires.ftc.robotcore.external.BlocksOpModeCompanion.hardwareMap;

import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;


public class  GoBuildaPWMLight {
    Servo PWMLight;


    // goBILDA RGB light colors (servo positions)
    public static final double OFF = 0;
    public static final double RED = .277;
    public static final double ORANGE = .333;
    public static final double YELLOW = .388;
    public static final double SAGE = .444;
    public static final double GREEN = .5;
    public static final double AZURE = .555;
    public static final double BLUE = .611;
    public static final double INDIGO = .666;
    public static final double VIOLET = .722;
    public static final double WHITE = 1.0;

    public GoBuildaPWMLight(HardwareMap hardwaremap, String LightName){

        // tryGet returns null if the robot configuration has no device with this name,
        // so a robot without the light still runs (SetColor then does nothing).
        PWMLight=hardwaremap.tryGet(Servo .class,LightName);


    }

    public void SetColor(double Value){

        if (PWMLight != null) {
            PWMLight.setPosition(Value);
        }
    }


}
