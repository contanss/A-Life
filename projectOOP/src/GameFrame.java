import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

public class GameFrame extends JFrame {
    public GameFrame() {
        setTitle("A Life");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);


        GamePanel gamePanel = new GamePanel();
        add(gamePanel);
        pack();
        setMinimumSize(new Dimension(850, 550));
        setLocationRelativeTo(null);

        setVisible(true);
        gamePanel.startGame();

        addWindowFocusListener(new WindowAdapter() {
            public void windowLostFocus(WindowEvent e) {
                gamePanel.clearMovementKeys();
            }
        });
    }
}
