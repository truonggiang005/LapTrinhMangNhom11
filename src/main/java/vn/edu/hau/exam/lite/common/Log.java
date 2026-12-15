package vn.edu.hau.exam.lite.common;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Ghi log ra màn hình: [giờ] [tên] nội dung. */
public final class Log {
    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("HH:mm:ss");

    private Log() { }

    public static void info(String who, String msg) {
        System.out.println("[" + LocalTime.now().format(F) + "] [" + who + "] " + msg);
    }
}
