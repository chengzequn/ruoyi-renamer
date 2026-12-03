package cn.chengzequn;

import com.alibaba.fastjson2.JSON;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RenamerConfig {

    public static final String CONFIG_RESOURCE = "rename-config.json";

    public String rootPath;
    public Map<String, String> contentReplace = new LinkedHashMap<>();
    public Map<String, String> dirReplace = new LinkedHashMap<>();
    public List<String> textSuffix = new ArrayList<>();
    public List<String> skipDir = new ArrayList<>();

    public static RenamerConfig load() throws IOException {
        InputStream in = RenamerConfig.class.getResourceAsStream("/" + CONFIG_RESOURCE);
        if (in == null) {
            throw new IllegalStateException("类路径下找不到配置文件：" + CONFIG_RESOURCE);
        }
        TextFileIO.TextData data = TextFileIO.readText(in);
        if (data == null) {
            throw new IllegalStateException("配置文件不是可识别的文本编码（UTF-8/GB18030）：classpath:" + CONFIG_RESOURCE);
        }
        RenamerConfig config = JSON.parseObject(data.content, RenamerConfig.class);
        if (config == null) {
            throw new IllegalStateException("配置文件内容为空");
        }
        if (config.contentReplace == null) config.contentReplace = new LinkedHashMap<>();
        if (config.dirReplace == null) config.dirReplace = new LinkedHashMap<>();
        if (config.textSuffix == null) config.textSuffix = new ArrayList<>();
        if (config.skipDir == null) config.skipDir = new ArrayList<>();
        return config;
    }

    public Path resolveRoot() throws IOException {
        return resolveRoot(null);
    }

    public Path resolveRoot(String rootPathOverride) throws IOException {
        String value = rootPathOverride == null || rootPathOverride.trim().isEmpty()
                ? rootPath
                : rootPathOverride;
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalStateException("根目录不能为空：请通过命令行参数传入，或配置 rootPath");
        }
        Path root = Paths.get(value).toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            throw new IllegalStateException("根目录不存在或不是目录：" + root);
        }
        return root.toRealPath();
    }
}
