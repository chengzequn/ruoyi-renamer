package cn.chengzequn;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class RunReport {

    private final List<String> lines = new ArrayList<>();

    public void log(String msg) {
        System.out.println(msg);
        lines.add(msg);
    }

    public void logException(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        log("❌ 异常：" + sw.toString());
    }

    public void write(Path path) throws IOException {
        Files.write(path, lines, StandardCharsets.UTF_8);
        System.out.println("✅ 报告已写入：" + path);
    }
}
