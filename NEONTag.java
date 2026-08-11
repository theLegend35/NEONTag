import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import javax.swing.*;
import javax.swing.border.LineBorder;

/*
 * NEON Tag — local 2-player tag on one keyboard.
 * Magenta uses arrow keys, Cyan uses WASD.
 * Tagger is bigger/faster; whoever has more tags when time runs out wins.
 */

class Game implements ActionListener {
    private static final int TAGGER_SPEED = 22;
    private static final int RUNNER_SPEED = 20;
    private static final int TAGGER_SIZE = 25;
    private static final int RUNNER_SIZE = 20;
    private static final int ROUND_SECONDS = 120;
    private static final int TAG_COOLDOWN_MS = 400;

    Timer countdownTimer;
    Timer moveTimer;
    JFrame frame;
    JLabel magenta, cyan, tagNotify, timerLabel, tagCenter, startScreen, gameDev;
    JButton closer, randomizeButton, help, pause, startButton, exitButton, startHelp;
    Random random;

    String tagger = "Magenta";
    String helpText;
    int magentaSpeed, cyanSpeed, magentaSize, cyanSize;
    int secondsLeft = ROUND_SECONDS;
    int magentaTags; // times Magenta successfully tagged
    int cyanTags;    // times Cyan successfully tagged
    boolean paused;
    boolean onStartScreen = true;
    long lastTagTime;

    Set<Integer> keysDown = new HashSet<>();

    public void startGame() {
        helpText = """
                Magenta moves with the arrow keys.
                Cyan moves with WASD.
                Tagger is bigger and a bit faster — catch the other player.
                Randomize dumps both of you somewhere new.
                You get 120 seconds. Good luck.""";

        random = new Random();

        frame = new JFrame("NEON Tag");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        frame.getContentPane().setBackground(Color.BLACK);
        frame.setLayout(null);

        int screenW = Toolkit.getDefaultToolkit().getScreenSize().width;
        int screenH = Toolkit.getDefaultToolkit().getScreenSize().height;

        // --- menu ---
        startScreen = new JLabel("NEON TAG", SwingConstants.CENTER);
        startScreen.setVerticalAlignment(SwingConstants.NORTH);
        startScreen.setFont(new Font("Comic Sans MS", Font.BOLD, 200));
        startScreen.setForeground(Color.magenta);
        startScreen.setBounds(0, 0, screenW, screenH);
        startScreen.setBackground(Color.cyan);
        startScreen.setOpaque(true);
        frame.add(startScreen, 0);

        startButton = menuButton("Start", Color.cyan, Color.magenta, (screenW / 2) - 100, 330);
        startButton.addActionListener(this);
        startScreen.add(startButton);

        startHelp = menuButton("Help", Color.blue, Color.green, (screenW / 2) - 100, 430);
        startHelp.addActionListener(this);
        startScreen.add(startHelp);

        exitButton = new JButton("X");
        exitButton.setFont(new Font("Comic Sans MS", Font.PLAIN, 15));
        exitButton.setForeground(Color.black);
        exitButton.setBackground(Color.red);
        exitButton.setBorder(new LineBorder(Color.BLACK, 2));
        exitButton.setOpaque(true);
        exitButton.setBounds(screenW - 45, 0, 45, 45);
        exitButton.setFocusable(false);
        exitButton.addActionListener(this);
        startScreen.add(exitButton);

        gameDev = new JLabel("By Dhruv Vinesh", SwingConstants.CENTER);
        gameDev.setFont(new Font("Comic Sans MS", Font.BOLD, 75));
        gameDev.setBounds((screenW / 2) - 300, 650, 600, 100);
        gameDev.setForeground(Color.magenta);
        startScreen.add(gameDev);

        // --- in-game HUD ---
        closer = hudButton("Exit", Color.black, Color.red, 0, 0, 65, 30);
        closer.addActionListener(this);
        frame.add(closer);

        randomizeButton = hudButton("Randomize", Color.black, Color.green, 70, 0, 100, 30);
        randomizeButton.addActionListener(this);
        frame.add(randomizeButton);

        tagNotify = new JLabel("The tagger is " + tagger, SwingConstants.CENTER);
        tagNotify.setForeground(Color.black);
        tagNotify.setBounds(173, 0, 150, 30);
        tagNotify.setBackground(Color.magenta);
        tagNotify.setOpaque(true);
        tagNotify.setVisible(false);
        frame.add(tagNotify);

        timerLabel = new JLabel(Integer.toString(ROUND_SECONDS), SwingConstants.CENTER);
        timerLabel.setForeground(Color.orange);
        timerLabel.setFont(new Font("Comic Sans MS", Font.BOLD, 13));
        timerLabel.setBounds(327, 0, 150, 30);
        timerLabel.setBackground(Color.blue);
        timerLabel.setOpaque(true);
        timerLabel.setVisible(false);
        frame.add(timerLabel);

        pause = hudButton("Pause", Color.black, Color.pink.darker(), 482, 0, 70, 30);
        pause.addActionListener(this);
        frame.add(pause);

        help = hudButton("Help", Color.black, Color.yellow, 556, 0, 60, 30);
        help.addActionListener(this);
        frame.add(help);

        tagCenter = new JLabel("TAG", SwingConstants.CENTER);
        tagCenter.setForeground(Color.magenta);
        tagCenter.setFont(new Font("Comic Sans MS", Font.BOLD, 200));
        tagCenter.setOpaque(false);
        tagCenter.setBounds((screenW - 500) / 2, (screenH - 500) / 2, 500, 500);
        tagCenter.setVisible(false);
        frame.add(tagCenter);

        frame.addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentResized(java.awt.event.ComponentEvent e) {
                tagCenter.setBounds((frame.getWidth() - 500) / 2, (frame.getHeight() - 500) / 2, 500, 500);
            }
        });

        magenta = playerLabel(Color.magenta.brighter());
        cyan = playerLabel(Color.cyan.brighter());
        resetRolesToMagentaTagger();

        frame.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    toggleFullscreen();
                    return;
                }
                keysDown.add(e.getKeyCode());
            }

            @Override
            public void keyReleased(KeyEvent e) {
                keysDown.remove(e.getKeyCode());
            }
        });

        countdownTimer = new Timer(1000, e -> {
            if (onStartScreen || paused) {
                return;
            }
            secondsLeft--;
            timerLabel.setText(Integer.toString(Math.max(secondsLeft, 0)));
            if (secondsLeft <= 0) {
                endGame();
            }
        });

        moveTimer = new Timer(16, this); // ~60 fps movement tick
        moveTimer.start();

        frame.setVisible(true);
        frame.requestFocusInWindow();
    }

    private JButton menuButton(String text, Color fg, Color bg, int x, int y) {
        JButton b = new JButton(text);
        b.setFont(new Font("Comic Sans MS", Font.BOLD, 50));
        b.setForeground(fg);
        b.setBackground(bg);
        b.setBorder(new LineBorder(Color.BLACK, 2));
        b.setOpaque(true);
        b.setBounds(x, y, 200, 60);
        b.setFocusable(false);
        return b;
    }

    private JButton hudButton(String text, Color fg, Color bg, int x, int y, int w, int h) {
        JButton b = new JButton(text);
        b.setForeground(fg);
        b.setBackground(bg);
        b.setOpaque(true);
        b.setBounds(x, y, w, h);
        b.setFocusable(false);
        b.setVisible(false);
        return b;
    }

    private JLabel playerLabel(Color color) {
        JLabel label = new JLabel();
        label.setBackground(color);
        label.setOpaque(true);
        label.setBorder(new LineBorder(Color.white.brighter(), 3));
        label.setVisible(false);
        return label;
    }

    private void resetRolesToMagentaTagger() {
        tagger = "Magenta";
        magentaSpeed = TAGGER_SPEED;
        cyanSpeed = RUNNER_SPEED;
        magentaSize = TAGGER_SIZE;
        cyanSize = RUNNER_SIZE;
        tagNotify.setBackground(Color.magenta);
        tagNotify.setText("The tagger is Magenta");
        tagCenter.setForeground(Color.magenta);
    }

    private void toggleFullscreen() {
        boolean wasUndecorated = frame.isUndecorated();
        frame.dispose();
        frame.setUndecorated(!wasUndecorated);
        frame.setVisible(true);
        frame.requestFocusInWindow();
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        Object src = e.getSource();

        if (src == closer || src == exitButton) {
            System.exit(0);
        } else if (src == randomizeButton) {
            randomizePositions();
        } else if (src == pause) {
            togglePause();
        } else if (src == startButton) {
            beginMatch();
        } else if (src == startHelp) {
            JOptionPane.showMessageDialog(frame, helpText);
        } else if (src == help) {
            boolean wasPaused = paused;
            if (!wasPaused) {
                togglePause();
            }
            JOptionPane.showMessageDialog(frame, helpText);
            if (!wasPaused) {
                togglePause();
            }
        } else if (src == moveTimer) {
            if (!onStartScreen && !paused) {
                handleMovement();
            }
        }
    }

    private void beginMatch() {
        onStartScreen = false;
        paused = false;
        secondsLeft = ROUND_SECONDS;
        magentaTags = 0;
        cyanTags = 0;
        keysDown.clear();
        lastTagTime = 0;

        startScreen.setVisible(false);
        closer.setVisible(true);
        help.setVisible(true);
        pause.setVisible(true);
        randomizeButton.setVisible(true);
        tagNotify.setVisible(true);
        timerLabel.setVisible(true);
        tagCenter.setVisible(true);
        magenta.setVisible(true);
        cyan.setVisible(true);

        frame.add(exitButton);
        frame.add(magenta, 0);
        frame.add(cyan, 0);

        resetRolesToMagentaTagger();
        applySizes();
        randomizePositions();

        timerLabel.setText(Integer.toString(ROUND_SECONDS));
        countdownTimer.restart();
        frame.requestFocusInWindow();
    }

    private void togglePause() {
        paused = !paused;
        pause.setText(paused ? "Resume" : "Pause");
        if (paused) {
            keysDown.clear();
        }
    }

    private int playAreaWidth() {
        return frame.isUndecorated() ? frame.getWidth() : frame.getContentPane().getWidth();
    }

    private int playAreaHeight() {
        return frame.isUndecorated() ? frame.getHeight() : frame.getContentPane().getHeight();
    }

    private void handleMovement() {
        int w = playAreaWidth();
        int h = playAreaHeight();

        // Magenta — arrows
        if (keysDown.contains(KeyEvent.VK_UP)) {
            magenta.setLocation(magenta.getX(), Math.max(magenta.getY() - magentaSpeed, 0));
        }
        if (keysDown.contains(KeyEvent.VK_DOWN) && magenta.getY() + magentaSpeed + magentaSize <= h) {
            magenta.setLocation(magenta.getX(), magenta.getY() + magentaSpeed);
        }
        if (keysDown.contains(KeyEvent.VK_LEFT) && magenta.getX() - magentaSpeed >= 0) {
            magenta.setLocation(magenta.getX() - magentaSpeed, magenta.getY());
        }
        if (keysDown.contains(KeyEvent.VK_RIGHT) && magenta.getX() + magentaSpeed + magentaSize <= w) {
            magenta.setLocation(magenta.getX() + magentaSpeed, magenta.getY());
        }

        // Cyan — WASD
        if (keysDown.contains(KeyEvent.VK_W)) {
            cyan.setLocation(cyan.getX(), Math.max(cyan.getY() - cyanSpeed, 0));
        }
        if (keysDown.contains(KeyEvent.VK_S) && cyan.getY() + cyanSpeed + cyanSize <= h) {
            cyan.setLocation(cyan.getX(), cyan.getY() + cyanSpeed);
        }
        if (keysDown.contains(KeyEvent.VK_A) && cyan.getX() - cyanSpeed >= 0) {
            cyan.setLocation(cyan.getX() - cyanSpeed, cyan.getY());
        }
        if (keysDown.contains(KeyEvent.VK_D) && cyan.getX() + cyanSpeed + cyanSize <= w) {
            cyan.setLocation(cyan.getX() + cyanSpeed, cyan.getY());
        }

        checkCollision();
    }

    public void randomizePositions() {
        int w = Math.max(playAreaWidth() - Math.max(magentaSize, cyanSize), 1);
        int h = Math.max(playAreaHeight() - Math.max(magentaSize, cyanSize), 1);

        magenta.setLocation(random.nextInt(w), random.nextInt(h));
        cyan.setLocation(random.nextInt(w), random.nextInt(h));

        // give a short grace period so a bad roll doesn't instantly re-tag
        lastTagTime = System.currentTimeMillis();
    }

    public void checkCollision() {
        if (System.currentTimeMillis() - lastTagTime < TAG_COOLDOWN_MS) {
            return;
        }
        if (!magenta.getBounds().intersects(cyan.getBounds())) {
            return;
        }

        lastTagTime = System.currentTimeMillis();

        if (tagger.equals("Magenta")) {
            magentaTags++;
            tagger = "Cyan";
            cyanSpeed = TAGGER_SPEED;
            cyanSize = TAGGER_SIZE;
            magentaSpeed = RUNNER_SPEED;
            magentaSize = RUNNER_SIZE;
            tagNotify.setBackground(Color.cyan);
            tagCenter.setForeground(Color.cyan);
        } else {
            cyanTags++;
            tagger = "Magenta";
            magentaSpeed = TAGGER_SPEED;
            magentaSize = TAGGER_SIZE;
            cyanSpeed = RUNNER_SPEED;
            cyanSize = RUNNER_SIZE;
            tagNotify.setBackground(Color.magenta);
            tagCenter.setForeground(Color.magenta);
        }

        tagNotify.setText("The tagger is " + tagger);
        applySizes();
        randomizePositions();
    }

    private void applySizes() {
        magenta.setSize(magentaSize, magentaSize);
        cyan.setSize(cyanSize, cyanSize);
    }

    public void endGame() {
        countdownTimer.stop();
        paused = true;
        keysDown.clear();

        String winner;
        if (magentaTags > cyanTags) {
            winner = "Magenta";
        } else if (cyanTags > magentaTags) {
            winner = "Cyan";
        } else {
            winner = "Nobody (tie)";
        }

        int option = JOptionPane.showOptionDialog(
                frame,
                winner + " wins!\nMagenta tags: " + magentaTags + "\nCyan tags: " + cyanTags
                        + "\n\nPlay again?",
                "Game Over",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.INFORMATION_MESSAGE,
                null,
                new Object[]{"Yes", "No"},
                "Yes"
        );

        if (option == JOptionPane.YES_OPTION) {
            beginMatch();
        } else {
            System.exit(0);
        }
    }
}

public class NEONTag {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Game().startGame());
    }
}
