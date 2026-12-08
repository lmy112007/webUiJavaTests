package sample.practice;

import com.autotest.common.config.DataLoader;
import com.autotest.common.report.AllureStep;
import com.autotest.common.report.GuardIgnore;
import com.autotest.common.runtime.UiTestBase;
import com.autotest.pages.expandtesting.ControlsPage;
import com.autotest.pages.expandtesting.DownloadPage;
import com.autotest.pages.expandtesting.ElementsPage;
import com.autotest.pages.expandtesting.NoticePage;
import com.autotest.pages.expandtesting.ScriptErrorPage;
import com.autotest.pages.expandtesting.SubscribePage;
import com.autotest.pages.expandtesting.UploadPage;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import lombok.extern.slf4j.Slf4j;
import org.testng.annotations.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static com.autotest.common.asserts.ui.UiAssert.assertCell;
import static com.autotest.common.asserts.ui.UiAssert.assertContains;
import static com.autotest.common.asserts.ui.UiAssert.assertCount;
import static com.autotest.common.asserts.ui.UiAssert.assertDisabled;
import static com.autotest.common.asserts.ui.UiAssert.assertEqual;

@Slf4j
@Feature("练习站")
public class PracticeTest extends UiTestBase {

    @Test(groups = {"smoke", "ui"})
    @Story("下载")
    @Severity(SeverityLevel.NORMAL)
    @Description("下载练习站上的稳定文本文件，核对文件名和内容，无论成败都删除本次文件。")
    public void downloadFile() {
        AllureStep.title("下载文件后核对内容并删除");
        Allure.parameter("数据", "下载 some-file.txt");
        log.info("用例数据 {}", "下载 some-file.txt");
        DownloadPage site = new DownloadPage();
        Path[] saved = new Path[1];
        try {
            AllureStep.run("下载文件并核对内容", () -> {
                saved[0] = site.downloadSample();
                assertEqual(saved[0].getFileName().toString(), "some-file.txt", "下载文件名");
                String content;
                try {
                    content = Files.readString(saved[0]);
                } catch (java.io.IOException ex) {
                    throw new IllegalStateException("读取下载文件失败", ex);
                }
                assertContains(content, "Welcome to the Practice Web App", "下载内容");
            });
        } finally {
            if (saved[0] != null) {
                try {
                    Files.deleteIfExists(saved[0]);
                    log.info("已删除下载文件 path={}", saved[0]);
                } catch (Exception ex) {
                    log.warn("删除下载文件失败 path={} 原因={}", saved[0], ex.getMessage());
                }
            }
        }
    }

    @Test(groups = {"ui"})
    @Story("上传")
    @Severity(SeverityLevel.NORMAL)
    @Description("从工程里选择一个小于 500KB 的文本文件上传，核对页面上出现该文件名。")
    @GuardIgnore(script = {"Assignment to constant variable."})
    public void uploadFile() {
        AllureStep.title("上传文本文件后页面显示文件名");
        Allure.parameter("数据", "上传文本文件");
        log.info("用例数据 {}", "上传文本文件");
        UploadPage site = new UploadPage();
        String fileName = "sample-upload.txt";
        AllureStep.run("选择文件并上传", () -> {
            site.upload(DataLoader.uploadFile(fileName));
            assertContains(site.bodyText(), fileName, "上传后的文件名");
        });
    }

    @Test(groups = {"ui"})
    @Story("iframe")
    @Severity(SeverityLevel.NORMAL)
    @Description("进入页面内的订阅框架，填写邮箱并提交，再读出框架里的成功文案。")
    @GuardIgnore(console = {"configured to be read-only"})
    public void iframeSubscribe() {
        AllureStep.title("在 iframe 中订阅后显示成功文案");
        Allure.parameter("数据", "iframe 内填写");
        SubscribePage site = new SubscribePage();
        AllureStep.run("在框架内提交订阅", () -> {
            site.subscribe("demo@example.com");
            assertEqual(site.successText(), "You are now subscribed!", "订阅成功文案");
        });
    }

    @Test(groups = {"ui"})
    @Story("不可编辑")
    @Severity(SeverityLevel.NORMAL)
    @Description("打开动态控件页，核对启用之前的文本框处于不可编辑状态。")
    public void inputDisabled() {
        AllureStep.title("输入框初始不可编辑");
        Allure.parameter("数据", "输入框不可编辑");
        ControlsPage site = new ControlsPage();
        AllureStep.run("核对输入框不可编辑", () -> assertDisabled(site.inputBox(), "启用前的文本框"));
    }

    @Test(groups = {"ui"})
    @Story("单元格")
    @Severity(SeverityLevel.NORMAL)
    @Description("在数据表中按姓氏找到 Smith，核对应付金额列。")
    public void tableDue() {
        AllureStep.title("核对 Smith 一行的应付金额");
        Allure.parameter("数据", "Smith 应付金额");
        new com.autotest.pages.expandtesting.TablePage();
        AllureStep.run("核对表格金额", () -> assertCell("Smith", 3, "$50.00", "Smith 的应付金额"));
    }

    @Test(groups = {"ui"})
    @Story("个数")
    @Severity(SeverityLevel.NORMAL)
    @Description("点击两次 Add Element，删除按钮从 1 个变成 2 个。")
    public void addElementCount() {
        AllureStep.title("连续添加后删除按钮个数增加");
        Allure.parameter("数据", "添加后个数增加");
        ElementsPage site = new ElementsPage();
        AllureStep.run("添加一个", () -> {
            site.add();
            assertCount(site.deleteButtons(), 1, "删除按钮");
        });
        AllureStep.run("再添加一个", () -> {
            site.add();
            assertCount(site.deleteButtons(), 2, "删除按钮");
        });
    }

    @Test(groups = {"ui"})
    @Story("结果文案")
    @Severity(SeverityLevel.NORMAL)
    @Description("点击加载新提示，核对提示里包含 Action。成功和失败两句都会出现这个词。")
    public void notificationMessage() {
        AllureStep.title("点击后出现操作结果提示");
        Allure.parameter("数据", "操作结果提示");
        NoticePage site = new NoticePage();
        AllureStep.run("加载新的提示", () -> {
            site.loadNew();
            assertContains(site.message(), "Action", "操作结果提示");
        });
    }

    @Test(groups = {"ui"})
    @Story("已知脚本错误")
    @Severity(SeverityLevel.MINOR)
    @Description("这个页面加载时会抛出一段固定的脚本异常。标记放行后，仍断言页面已经打开。")
    @GuardIgnore(script = {"reading 'xyz'"}, console = {"reading 'xyz'"})
    public void knownScriptError() {
        AllureStep.title("已知脚本错误不导致用例失败");
        Allure.parameter("数据", "已知脚本错误");
        ScriptErrorPage site = new ScriptErrorPage();
        AllureStep.run("打开会触发脚本异常的页面", () -> assertContains(site.title(), "JavaScript Error", "页面标题"));
    }
}
