# Jenkins 配置

在已经跑 Python 界面任务的这台 Windows 上，另建一个任务跑本工程。Jenkins 必须在当前登录用户的窗口里运行，Chrome 才会出现在桌面上。

Python 任务是工作日 9:00。本任务用工作日 10:00，避免两套浏览器同时抢桌面。

| 项 | 值 |
| --- | --- |
| 任务名 | `web-ui-tests-java` |
| 类型 | 构建一个自由风格的软件项目 |
| 源码管理 | None |
| 日程 | `0 10 * * 1-5` |
| 构建步骤 | Execute Windows batch command |
| 执行目录 | `C:\work\web-ui-tests-java` |
| JDK | 系统 `JAVA_HOME`，Temurin 21 |
| Maven | 3.10.2，并且在 PATH 里排在旧版本前面 |
| Allure | 2.35 命令行。本机若仍是 2.21，先安装 2.35 再把 `allure` 指过去 |

构建步骤：

```bat
chcp 65001 >nul
if not exist C:\work\web-ui-tests-java\.git git clone <仓库地址> C:\work\web-ui-tests-java
if not exist C:\work\web-ui-tests-java\.env copy /Y "<本机开发目录>\.env" C:\work\web-ui-tests-java\.env
if not exist C:\work\web-ui-tests-java\testdata mkdir C:\work\web-ui-tests-java\testdata
if not exist C:\work\web-ui-tests-java\testdata\accounts.properties copy /Y "<本机开发目录>\testdata\accounts.properties" C:\work\web-ui-tests-java\testdata\accounts.properties
if not exist C:\work\web-ui-tests-java\testdata\contact.properties copy /Y "<本机开发目录>\testdata\contact.properties" C:\work\web-ui-tests-java\testdata\contact.properties
cd /d C:\work\web-ui-tests-java
set GIT_PULL=true
set HEADLESS=false
set TEST_GROUPS=
mvn -DskipTests compile exec:java -Dexec.mainClass=com.autotest.job.RunJob
```

`TEST_GROUPS` 留空跑全量。只跑冒烟时改成 `set TEST_GROUPS=smoke`。

这条 Maven 命令会按 `GIT_PULL` 决定是否拉取代码、执行 `mvn test`、生成 HTML、按 `.env` 上传，并发送钉钉。用例失败也会出报告。本地自己执行 `mvn test` 不会发钉钉。Windows 和 Mac 都用这一条。

报告写到 `.env` 里 `REPORT_DIR` 下的 `年/月/日/web-ui-java-时间`。`REPORT_PLACE=aliyun` 时上传到 `REPORT_REMOTE_DIR`，与 Python 报告目录分开。钉钉正文第一行是「Java 界面自动化」。

拉取不能快进、没有 Allure 命令、上传失败时，钉钉分别写「拉取代码失败，本次未跑用例」「报告未生成」「报告未上传」。
