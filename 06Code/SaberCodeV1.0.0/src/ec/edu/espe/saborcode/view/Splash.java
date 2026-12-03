package ec.edu.espe.saborcode.view;

import java.awt.Color;
import java.awt.Font;
import java.awt.BorderLayout;
import javax.swing.*;
import java.util.concurrent.CountDownLatch;

public class Splash {
    public static void show(boolean console) throws InterruptedException {
        if (console) {
            System.out.println("============================");
            System.out.println("         SABORCODE          ");
            System.out.println("    Sistema de restaurante  ");
            System.out.println("============================");
            return;
        }
        CountDownLatch done = new CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            JWindow window = new JWindow();
            JPanel panel = new JPanel(new BorderLayout(0, 12));
            panel.setBackground(new Color(45, 34, 28));
            panel.setBorder(BorderFactory.createEmptyBorder(30, 35, 30, 35));
            JLabel title = new JLabel("SABORCODE", SwingConstants.CENTER);
            title.setFont(new Font("SansSerif", Font.BOLD, 36));
            title.setForeground(new Color(255, 181, 91));
            JLabel subtitle = new JLabel("Sistema de gestion de restaurante", SwingConstants.CENTER);
            subtitle.setForeground(Color.WHITE);
            JProgressBar progress = new JProgressBar();
            progress.setIndeterminate(true);
            panel.add(title, BorderLayout.NORTH);
            panel.add(subtitle, BorderLayout.CENTER);
            panel.add(progress, BorderLayout.SOUTH);
            window.setContentPane(panel);
            window.setSize(450, 220);
            window.setLocationRelativeTo(null);
            window.setVisible(true);
            Timer timer = new Timer(1500, e -> {
                window.dispose();
                done.countDown();
            });
            timer.setRepeats(false);
            timer.start();
        });
        done.await();
    }
}
