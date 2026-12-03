# ruoyi-renamer

一个用于批量重命名 RuoYi / yudao 类项目的命令行工具。它会：

1. 按 `contentReplace` 替换文本内容；
2. 按 `contentReplace` 替换文件名；
3. 按 `dirReplace` 重命名目录，并清理改名后遗留的空目录；
4. 对目录名做子串替换，处理模块名中包含旧名字的情况；
5. 将扫描、跳过、处理、重命名的明细写入报告文件。

## 构建

项目使用 JDK 8：

```powershell
mvn clean package
```

产物为：

```text
target/renamer-1.0.0.jar
```

推送到 `release` 分支时，GitHub Actions 会自动构建并上传 jar 产物。

## 使用

配置文件从 jar 内的 `classpath:rename-config.json` 读取，位于源码目录：

```text
src/main/resources/rename-config.json
```

运行时根目录可以通过命令行参数传入，优先于配置文件中的 `rootPath`：

```powershell
java -jar target/renamer-1.0.0.jar D:\workspace\your-project
```

不传参数时使用配置中的 `rootPath`。

## 配置说明

示例：

```json
{
  "rootPath": ".",
  "contentReplace": {
    "cn.iocoder.yudao": "cn.hashcloud",
    "yudao": "hashcloud",
    "Yudao": "Hashcloud"
  },
  "dirReplace": {
    "cn/iocoder/yudao": "cn/hashcloud"
  },
  "textSuffix": [
    ".java", ".xml", ".yaml", ".yml", ".sql",
    ".properties", ".md", ".sh", ".vm", ".json"
  ],
  "skipDir": [
    "target", ".git", ".idea", "node_modules"
  ]
}
```

| 字段 | 说明 |
| --- | --- |
| `rootPath` | 默认根目录；命令行第一个非空参数会覆盖它 |
| `contentReplace` | 用于替换文件内容；也用于替换**文件名**。键不能为空，区分大小写 |
| `dirReplace` | 用于替换**目录名**。支持简单目录名，也支持 `a/b/c` 形式的多级路径 |
| `textSuffix` | 参与内容替换的文件后缀，不区分大小写 |
| `skipDir` | 跳过的目录名；命中后整个子树都不处理 |

目录替换规则：

- 值为多级路径时，按相对路径整体替换，例如 `src/main/java/cn/iocoder/yudao` → `src/main/java/cn/hashcloud`
- 多级路径的末段同时作为目录名子串替换规则，例如 `yudao` → `hashcloud`，可把 `ruoyi-yudao` 改为 `ruoyi-hashcloud`
- 简单键同样对目录名做子串替换
- 改名后只清理因本次改名而变空、且位于受影响路径上的目录，不会删除根目录

## 编码处理

读取文本时按以下顺序识别编码：

1. UTF-8 BOM
2. UTF-16LE / UTF-16BE BOM
3. 严格 UTF-8
4. GB18030（兼容 GBK）

回写时使用原编码并保留 BOM，避免把 GBK 文件改成 UTF-8。

## 日志与报告

运行时终端会打印日志，同时写入执行目录下的 `renamer-report.txt`：

```text
扫描文件：...
处理文件：...（编码：UTF-8）
修改文件内容：...
重命名文件：... -> ...
跳过文件（后缀不在 textSuffix 中）：...
跳过目录（不扫描其下文件）：...
重命名目录：... -> ...
删除空目录：...
文件扫描汇总：扫描 N 个，处理 N 个，重命名 N 个，跳过 N 个
```

`renamer-report.txt` 和 `target/` 已加入 `.gitignore`。

## 注意

- 工具会直接修改文件，建议先提交或备份代码。
- 文件名、目录名和内容替换都是**区分大小写**的字符串替换；如需处理大小写变体，请显式配置多条规则。
- 目标文件或目录已存在时会跳过，不会覆盖。
