package cn.chengzequn;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DirectoryRenamer {

    private final RenamerConfig config;
    private final RunReport report;
    private final Set<Path> affectedParents = new LinkedHashSet<>();

    public DirectoryRenamer(RenamerConfig config, RunReport report) {
        this.config = config;
        this.report = report;
    }

    public void rename(Path root) throws IOException {
        affectedParents.clear();

        List<Path> dirs = collectAllDirs(root);
        dirs.sort(Comparator.comparingInt(Path::getNameCount).reversed());
        for (Path dir : dirs) {
            renameOne(root, dir);
        }
        removeEmptyDirs(root);
    }

    private void renameOne(Path root, Path dir) throws IOException {
        Path current = dir;
        String relative = toRelative(root, current);
        String lastName = current.getFileName().toString();

        for (Map.Entry<String, String> entry : config.dirReplace.entrySet()) {
            String oldDir = entry.getKey();
            String newDir = entry.getValue();
            if (oldDir == null || oldDir.isEmpty() || newDir == null || newDir.isEmpty()) {
                continue;
            }

            String normalizedOld = oldDir.replace('\\', '/');
            String normalizedNew = newDir.replace('\\', '/');
            Path target = null;

            if (normalizedOld.contains("/")) {
                if (relative.equals(normalizedOld) || relative.endsWith("/" + normalizedOld)) {
                    String prefix = relative.substring(0, relative.length() - normalizedOld.length());
                    target = root.resolve(prefix + normalizedNew);
                } else {
                    String oldLeaf = lastSegment(normalizedOld);
                    String newLeaf = lastSegment(normalizedNew);
                    if (!oldLeaf.equals(newLeaf) && lastName.contains(oldLeaf)) {
                        target = current.resolveSibling(lastName.replace(oldLeaf, newLeaf));
                    }
                }
            } else if (lastName.contains(normalizedOld)) {
                target = current.resolveSibling(lastName.replace(normalizedOld, normalizedNew));
            }

            if (target == null || target.equals(current)) {
                continue;
            }
            if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                report.log("跳过，目标目录已存在：" + target);
                break;
            }

            remapAffectedParents(current, target);
            Path sourceParent = current.getParent();
            if (sourceParent != null) {
                affectedParents.add(sourceParent);
            }
            Path targetParent = target.getParent();
            if (targetParent != null && !Files.isDirectory(targetParent)) {
                Files.createDirectories(targetParent);
            }
            Files.move(current, target);
            report.log("重命名目录：" + current + " -> " + target);
            break;
        }
    }

    private void remapAffectedParents(Path current, Path target) {
        for (Path parent : new ArrayList<>(affectedParents)) {
            if (parent.startsWith(current)) {
                affectedParents.remove(parent);
                affectedParents.add(target.resolve(current.relativize(parent)));
            }
        }
    }

    private void removeEmptyDirs(Path root) throws IOException {
        for (Path parent : affectedParents) {
            Path dir = parent;
            while (dir != null && !dir.equals(root) && dir.startsWith(root)) {
                if (!Files.isDirectory(dir)) {
                    dir = dir.getParent();
                    continue;
                }
                if (!isEmpty(dir)) {
                    break;
                }
                try {
                    Files.delete(dir);
                    report.log("删除空目录：" + dir);
                } catch (IOException e) {
                    report.log("删除空目录失败：" + dir + "（" + e.getMessage() + "）");
                    break;
                }
                dir = dir.getParent();
            }
        }
    }

    private static boolean isEmpty(Path dir) throws IOException {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            return !stream.iterator().hasNext();
        }
    }

    private List<Path> collectAllDirs(Path root) throws IOException {
        final List<Path> result = new ArrayList<>();
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (dir.equals(root)) {
                    return FileVisitResult.CONTINUE;
                }
                if (isSkippedDir(dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                result.add(dir);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) {
                report.log("⚠️ 无法访问：" + file + "（" + exc.getMessage() + "）");
                return FileVisitResult.CONTINUE;
            }
        });
        return result;
    }

    private boolean isSkippedDir(Path dir) {
        Path name = dir.getFileName();
        return name != null && config.skipDir.contains(name.toString());
    }

    private static String lastSegment(String path) {
        int idx = path.lastIndexOf('/');
        return idx >= 0 ? path.substring(idx + 1) : path;
    }

    private static String toRelative(Path root, Path path) {
        return root.relativize(path).toString().replace('\\', '/');
    }
}
