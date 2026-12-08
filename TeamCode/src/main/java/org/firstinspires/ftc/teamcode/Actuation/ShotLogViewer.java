package org.firstinspires.ftc.teamcode.Actuation;

import android.content.Context;

import com.qualcomm.robotcore.util.WebHandlerManager;

import org.firstinspires.ftc.ftccommon.external.WebHandlerRegistrar;
import org.firstinspires.ftc.robotcore.internal.system.AppUtil;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import java.util.regex.Pattern;

import fi.iki.elonen.NanoHTTPD;

/**
 * A web page on the Robot Controller that plots the shot logs written by ShotLogger.
 *
 * Connect a laptop to the robot's Wi-Fi and open:
 *     http://192.168.43.1:8080/shots
 *
 * The page lists every file in /sdcard/FIRST/ShotLogs/ (newest first) and plots
 * flywheel speed vs. setpoint, motor/feeder power and battery voltage for the
 * selected shot. It needs no internet, so it works at competition.
 *
 * Addresses served:
 *   /shots              the page itself (TeamCode/src/main/assets/shotviewer.html)
 *   /shots/list         JSON list of log files: [{"name":..., "size":..., "time":...}, ...]
 *   /shots/file?name=X  the raw CSV for one log file
 *
 * The SDK finds the @WebHandlerRegistrar method on start-up, the same way FTC Dashboard
 * attaches itself, so nothing needs to be called from an OpMode.
 */
public class ShotLogViewer {

    // Only allow plain log file names, so the page can never read other files on the hub.
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_\\-]+\\.csv");

    private static File logDir() {
        return new File(AppUtil.FIRST_FOLDER, "ShotLogs");
    }

    @WebHandlerRegistrar
    public static void attachWebServer(Context context, WebHandlerManager manager) {
        final Context appContext = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;

        manager.register("/shots", session -> {
            try (InputStream in = appContext.getAssets().open("shotviewer.html")) {
                return noCache(NanoHTTPD.newFixedLengthResponse(
                        NanoHTTPD.Response.Status.OK, "text/html; charset=utf-8", readAll(in)));
            }
        });
        // Allow a trailing slash too.
        manager.register("/shots/", manager.getRegistered("/shots"));

        manager.register("/shots/list", session -> {
            File[] files = logDir().listFiles((dir, name) -> SAFE_NAME.matcher(name).matches());
            if (files == null) {
                files = new File[0];
            }
            Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < files.length; i++) {
                if (i > 0) json.append(',');
                json.append("{\"name\":\"").append(files[i].getName())
                        .append("\",\"size\":").append(files[i].length())
                        .append(",\"time\":").append(files[i].lastModified())
                        .append('}');
            }
            json.append(']');
            return noCache(NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.OK, "application/json", json.toString()));
        });

        manager.register("/shots/file", session -> {
            Map<String, String> params = session.getParms();
            String name = params.get("name");
            if (name == null || !SAFE_NAME.matcher(name).matches()) {
                return NanoHTTPD.newFixedLengthResponse(
                        NanoHTTPD.Response.Status.BAD_REQUEST, "text/plain", "bad file name");
            }
            File file = new File(logDir(), name);
            if (!file.isFile()) {
                return NanoHTTPD.newFixedLengthResponse(
                        NanoHTTPD.Response.Status.NOT_FOUND, "text/plain", "no such log: " + name);
            }
            try (InputStream in = new FileInputStream(file)) {
                NanoHTTPD.Response response = NanoHTTPD.newFixedLengthResponse(
                        NanoHTTPD.Response.Status.OK, "text/csv", readAll(in));
                if ("1".equals(params.get("download"))) {
                    response.addHeader("Content-Disposition", "attachment; filename=\"" + name + "\"");
                }
                return noCache(response);
            }
        });
    }

    private static NanoHTTPD.Response noCache(NanoHTTPD.Response response) {
        response.addHeader("Cache-Control", "no-store");
        return response;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) != -1) {
            out.write(buffer, 0, n);
        }
        return out.toString("UTF-8");
    }
}
