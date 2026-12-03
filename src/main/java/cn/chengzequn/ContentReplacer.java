package cn.chengzequn;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ContentReplacer {

    private final RenamerConfig config;
    private final RunReport report;
    private int scannedFiles;
    private int processedFiles;
    private int skippedFiles;
    private int renamedFiles;

    public ContentReplacer(RenamerConfig config, RunReport report) {
        this.config = config;
        this.report = report;
    }

    public void replace(Path root) throws IOException {
        scannedFiles = 0;
        processedFiles = 0;
        skippedFiles = 0;
        renamedFiles = 0;

        List<Path> files = collectAllFiles(root);
        for (Path file : files) {
            processOneFile(file);
        }

        report.log("文件扫描汇总：扫描 " + scannedFiles + " 个，处理 " + processedFiles
                + " 个，重命名 " + renamedFiles + " 个，跳过 " + skippedFiles + " 个");
    }

    private List<Path> collectAllFiles(Path root) throws IOException {
        final List<Path> result = new ArrayList<>();
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (!dir.equals(root) && isSkippedDir(dir)) {
                    report.log("跳过目录（不扫描其下文件）：" + dir);
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                result.add(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) {
                skippedFiles++;
                report.log("跳过文件（无法访问）：" + file + "（" + exc.getMessage() + "）");
                return FileVisitResult.CONTINUE;
            }
        });
        return result;
    }

    private void processOneFile(Path file) throws IOException {
        scannedFiles++;
        report.log("扫描文件：" + file);

        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            skippedFiles++;
            report.log("跳过文件（非普通文件）：" + file);
            return;
        }

        Path current = renameFile(file);
        if (!isTextFile(current.getFileName().toString())) {
            skippedFiles++;
            report.log("跳过文件（后缀不在 textSuffix 中）：" + current);
            return;
        }

        try {
            processFile(current);
        } catch (IOException e) {
            skippedFiles++;
            report.log("跳过文件（处理失败）：" + current + "（" + e.getMessage() + "）");
        }
    }

    private Path renameFile(Path file) throws IOException {
        String fileName = file.getFileName().toString();
        String newName = fileName;
        for (Map.Entry<String, String> entry : config.contentReplace.entrySet()) {
            String from = entry.getKey();
            String to = entry.getValue();
            if (from == null || from.isEmpty() || to == null || to.isEmpty()) {
                continue;
            }
            newName = newName.replace(from, to);
        }
        if (newName.equals(fileName)) {
            return file;
        }

        Path target = file.resolveSibling(newName);
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            report.log("跳过文件重命名（目标已存在）：" + target);
            return file;
        }
        Files.move(file, target);
        renamedFiles++;
        report.log("重命名文件：" + file + " -> " + target);
        return target;
    }

    private void processFile(Path file) throws IOException {
        TextFileIO.TextData data = TextFileIO.readText(file);
        if (data == null) {
            skippedFiles++;
            report.log("跳过文件（编码无法识别）：" + file);
            return;
        }

        processedFiles++;
        report.log("处理文件：" + file + "（编码：" + data.charset.name() + "）");

        String newContent = data.content;
        for (Map.Entry<String, String> entry : config.contentReplace.entrySet()) {
            String from = entry.getKey();
            if (from == null || from.isEmpty()) {
                continue;
            }
            String to = entry.getValue() == null ? "" : entry.getValue();
            newContent = newContent.replace(from, to);
        }
        if (!newContent.equals(data.content)) {
            TextFileIO.writeText(file, data, newContent);
            report.log("修改文件内容：" + file + "（编码：" + data.charset.name() + "）");
        }
    }

    private boolean isTextFile(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        return config.textSuffix.stream()
                .filter(s -> s != null && !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT))
                .anyMatch(lower::endsWith);
    }

    private boolean isSkippedDir(Path dir) {
        Path name = dir.getFileName();
        return name != null && config.skipDir.contains(name.toString());
    }
}
