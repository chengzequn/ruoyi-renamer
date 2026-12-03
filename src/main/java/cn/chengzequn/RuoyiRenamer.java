package cn.chengzequn;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class RuoyiRenamer {

    // 报告文件相对于【执行目录】；配置文件从 classpath 读取
    private static final String REPORT_FILE = "renamer-report.txt";

    private RuoyiRenamer() {
    }

    public static void main(String[] args) {
        RunReport report = new RunReport();
        try {
            String rootArg = args.length > 0 && args[0] != null && !args[0].trim().isEmpty()
                    ? args[0]
                    : null;
            RenamerConfig config = RenamerConfig.load();
            Path root = config.resolveRoot(rootArg);

            report.log("===== 重命名工具启动 =====");
            report.log("根目录：" + root);
            report.log("根目录来源：" + (rootArg == null ? "配置文件 rootPath" : "命令行参数"));
            report.log("配置文件：classpath:" + RenamerConfig.CONFIG_RESOURCE);

            new ContentReplacer(config, report).replace(root);
            report.log("===== 文件内容替换完成 =====");

            new DirectoryRenamer(config, report).rename(root);
            report.log("===== 目录重命名完成 =====");
        } catch (Exception e) {
            report.logException(e);
        }

        try {
            report.write(Paths.get(REPORT_FILE));
        } catch (IOException e) {
            System.err.println("写入报告失败：" + e);
        }
    }
}
