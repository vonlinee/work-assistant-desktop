package org.assistant;

import me.friwi.jcefmaven.CefAppBuilder;
import me.friwi.jcefmaven.CefInitializationException;
import me.friwi.jcefmaven.MavenCefAppHandlerAdapter;
import me.friwi.jcefmaven.UnsupportedPlatformException;
import org.cef.CefApp;
import org.cef.CefClient;
import org.cef.browser.CefBrowser;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;

public class JcefDemoApp {

    public static void main(String[] args) {
        // 确保在 Swing 事件调度线程中启动界面
        SwingUtilities.invokeLater(() -> {
            try {
                new JcefDemoApp().initAndShow();
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    private void initAndShow() throws UnsupportedPlatformException, CefInitializationException, IOException, InterruptedException {
        // 1. 配置 CefAppBuilder
        CefAppBuilder builder = new CefAppBuilder();
        // 设置 Chromium 依赖包的本地解压安装目录
        builder.setInstallDir(new File("jcef-bundle"));
        // 禁用离屏渲染（OSR），使用原生窗口渲染（性能更好）
        builder.getCefSettings().windowless_rendering_enabled = false;

        // 绑定应用退出事件
        builder.setAppHandler(new MavenCefAppHandlerAdapter() {
            @Override
            public void stateHasChanged(CefApp.CefAppState state) {
                if (state == CefApp.CefAppState.TERMINATED) {
                    System.exit(0);
                }
            }
        });

        // 2. 构建 CefApp（首次运行会自动下载约 100MB+ 的原生包，请保持网络畅通）
        CefApp cefApp = builder.build();

        // 3. 创建客户端与浏览器实例
        CefClient client = cefApp.createClient();
        // 参数说明：初始URL、是否离屏渲染、是否透明
        CefBrowser browser = client.createBrowser("https://baidu.com", false, false);
        Component browserUI = browser.getUIComponent();

        // 4. 创建 Swing 主窗口并嵌入浏览器组件
        JFrame frame = new JFrame("JCEF 浏览器 Demo");
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.setSize(1200, 800);
        frame.setLocationRelativeTo(null);

        // 顶部简单地址栏
        JTextField addressBar = new JTextField("https://baidu.com");
        addressBar.addActionListener(e -> browser.loadURL(addressBar.getText()));

        frame.getContentPane().add(addressBar, BorderLayout.NORTH);
        frame.getContentPane().add(browserUI, BorderLayout.CENTER);

        // 5. 优雅关闭，释放 Chromium 进程资源
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                CefApp.getInstance().dispose();
                frame.dispose();
            }
        });

        frame.setVisible(true);
    }
}
