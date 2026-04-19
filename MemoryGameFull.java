import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/**
 * Single-file Memory Game (Login/Signup/Profile/Leaderboard)
 * - Human-readable storage in players_data.txt
 * - Run: javac MemoryGameFull.java
 *        java MemoryGameFull
 */
public class MemoryGameFull {
    // ----------------------------- Player & Score classes -----------------------------
    static class GameScore {
        int score;
        int attempts;
        int timeTaken; // seconds
        String difficulty;
        boolean won;
        String timestamp;

        GameScore(int score, int attempts, int timeTaken, String difficulty, boolean won) {
            this.score = score;
            this.attempts = attempts;
            this.timeTaken = timeTaken;
            this.difficulty = difficulty;
            this.won = won;
            this.timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        }

        // CSV-friendly encoding: score,attempts,time,difficulty,won,timestamp
        String encode() {
            return String.format("%d,%d,%d,%s,%b,%s", score, attempts, timeTaken, escape(difficulty), won, escape(timestamp));
        }

        static GameScore decode(String s) {
            try {
                String[] parts = splitPreserve(s, ',', 6);
                int sc = Integer.parseInt(parts[0]);
                int at = Integer.parseInt(parts[1]);
                int tm = Integer.parseInt(parts[2]);
                String diff = unescape(parts[3]);
                boolean w = Boolean.parseBoolean(parts[4]);
                String ts = unescape(parts[5]);
                GameScore gs = new GameScore(sc, at, tm, diff, w);
                gs.timestamp = ts; // keep original timestamp
                return gs;
            } catch (Exception ex) {
                return null;
            }
        }

        static String escape(String in) {
            return in.replace("|", "\\|").replace(",", "\\,");
        }

        static String unescape(String in) {
            return in.replace("\\|", "|").replace("\\,", ",");
        }

        static String[] splitPreserve(String s, char sep, int expected) {
            ArrayList<String> parts = new ArrayList<>();
            StringBuilder cur = new StringBuilder();
            boolean esc = false;
            for (int i = 0; i < s.length(); ++i) {
                char c = s.charAt(i);
                if (esc) {
                    cur.append(c);
                    esc = false;
                } else if (c == '\\') {
                    esc = true;
                } else if (c == sep && parts.size() < expected - 1) {
                    parts.add(cur.toString());
                    cur.setLength(0);
                } else {
                    cur.append(c);
                }
            }
            parts.add(cur.toString());
            return parts.toArray(new String[0]);
        }
    }

    static class Player {
        String username;
        String password;
        int totalGamesPlayed = 0;
        int totalWins = 0;
        List<GameScore> scores = new ArrayList<>();

        Player(String username, String password) {
            this.username = username;
            this.password = password;
        }

        void addGameScore(GameScore gs) {
            scores.add(gs);
            totalGamesPlayed++;
            if (gs.won) totalWins++;
        }

        int getBestScore() {
            return scores.stream().filter(s -> s.won).mapToInt(s -> s.score).max().orElse(0);
        }

        // encode as single line:
        // username|password|games|wins|score1;score2;score3
        String encode() {
            StringBuilder sb = new StringBuilder();
            sb.append(escape(username)).append("|").append(escape(password)).append("|")
                    .append(totalGamesPlayed).append("|").append(totalWins).append("|");
            boolean first = true;
            for (GameScore gs : scores) {
                if (!first) sb.append(";");
                sb.append(escape(gs.encode()));
                first = false;
            }
            return sb.toString();
        }

        static Player decode(String line) {
            try {
                String[] parts = splitPreserve(line, '|', 5);
                String user = unescape(parts[0]);
                String pass = unescape(parts[1]);
                Player p = new Player(user, pass);
                p.totalGamesPlayed = Integer.parseInt(parts[2]);
                p.totalWins = Integer.parseInt(parts[3]);
                if (parts.length >= 5 && parts[4].length() > 0) {
                    String[] scor = parts[4].split(";");
                    for (String s : scor) {
                        String decoded = unescape(s);
                        GameScore gs = GameScore.decode(decoded);
                        if (gs != null) p.scores.add(gs);
                    }
                }
                return p;
            } catch (Exception ex) {
                return null;
            }
        }

        static String escape(String in) {
            return in.replace("\\", "\\\\").replace("|", "\\|").replace(";", "\\;").replace(",", "\\,");
        }

        static String unescape(String in) {
            return in.replace("\\,", ",").replace("\\;", ";").replace("\\|", "|").replace("\\\\", "\\");
        }

        static String[] splitPreserve(String s, char sep, int expected) {
            ArrayList<String> parts = new ArrayList<>();
            StringBuilder cur = new StringBuilder();
            boolean esc = false;
            for (int i = 0; i < s.length(); ++i) {
                char c = s.charAt(i);
                if (esc) {
                    cur.append(c);
                    esc = false;
                } else if (c == '\\') {
                    esc = true;
                } else if (c == sep && parts.size() < expected - 1) {
                    parts.add(cur.toString());
                    cur.setLength(0);
                } else {
                    cur.append(c);
                }
            }
            parts.add(cur.toString());
            return parts.toArray(new String[0]);
        }
    }

    // ----------------------------- Player Database (text-based) -----------------------------
    static class PlayerDatabase {
        private static final String FILE = "players_data.txt";
        private Map<String, Player> players = new HashMap<>();

        PlayerDatabase() {
            load();
        }

        synchronized void load() {
            players.clear();
            File f = new File(FILE);
            if (!f.exists()) return;
            try (BufferedReader br = new BufferedReader(new FileReader(f))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.trim().isEmpty()) continue;
                    Player p = Player.decode(line);
                    if (p != null) players.put(p.username, p);
                }
            } catch (IOException ex) {
                System.err.println("Error reading players file: " + ex.getMessage());
            }
        }

        synchronized void save() {
            File f = new File(FILE);
            try (PrintWriter pw = new PrintWriter(new FileWriter(f))) {
                for (Player p : players.values()) {
                    pw.println(p.encode());
                }
            } catch (IOException ex) {
                System.err.println("Error saving players file: " + ex.getMessage());
            }
        }

        synchronized boolean register(String username, String password) {
            if (players.containsKey(username)) return false;
            Player p = new Player(username, password);
            players.put(username, p);
            save();
            return true;
        }

        synchronized Player login(String username, String password) {
            Player p = players.get(username);
            if (p != null && p.password.equals(password)) return p;
            return null;
        }

        synchronized void updatePlayer(Player p) {
            players.put(p.username, p);
            save();
        }

        synchronized List<GameScore> getTopScores(String difficulty, int limit) {
            List<GameScore> all = new ArrayList<>();
            for (Player p : players.values()) {
                for (GameScore gs : p.scores) {
                    if (gs.difficulty.equalsIgnoreCase(difficulty) && gs.won) all.add(gs);
                }
            }
            all.sort((a, b) -> Integer.compare(b.score, a.score));
            return all.subList(0, Math.min(limit, all.size()));
        }
    }

    // ----------------------------- Memory Game UI & Logic -----------------------------
    private JFrame frame;
    private JPanel cardPanel;
    private JLabel timerLabel;
    private JLabel attemptsLabel;
    private JLabel scoreLabel;
    private JLabel playerLabel;
    private JButton pauseButton;

    private Player currentPlayer;
    private PlayerDatabase database;
    private int size;
    private String difficulty;
    private Color[][] cards;
    private JButton[][] buttons;
    private List<Point> flipped;
    private int matches = 0;
    private int attempts = 0;
    private int score = 0;
    private int consecutiveMatches = 0;
    private boolean gamePaused = false;
    private int maxTime = 120;
    private int remainingTime;
    private java.util.Timer timer;

    private static final Color COVER = new Color(70, 70, 70);

    private final Color[] colorList = {
            new Color(255, 99, 71), new Color(60, 179, 113), new Color(255, 165, 0),
            new Color(30, 144, 255), new Color(147, 112, 219), new Color(255, 215, 0),
            new Color(0, 206, 209), new Color(255, 69, 0), new Color(124, 252, 0),
            new Color(255, 192, 203), new Color(139, 69, 19), new Color(0, 128, 0),
            new Color(75, 0, 130), new Color(255, 0, 255), new Color(210, 105, 30),
            new Color(106, 90, 205), new Color(173, 216, 230), new Color(240, 128, 128),
            new Color(152, 251, 152), new Color(244, 164, 96), new Color(216, 191, 216),
            new Color(0, 191, 255), new Color(255, 20, 147), new Color(127, 255, 212),
            new Color(178, 34, 34), new Color(205, 133, 63), new Color(100, 149, 237),
            new Color(255, 255, 0), new Color(199, 21, 133), new Color(0, 255, 127),
            new Color(255, 140, 0), new Color(112, 128, 144)
    };

    public MemoryGameFull(Player player, PlayerDatabase db, int size, String difficulty) {
        this.currentPlayer = player;
        this.database = db;
        this.size = size;
        this.difficulty = difficulty;
        switch (difficulty) {
            case "Easy": maxTime = 180; break;
            case "Medium": maxTime = 120; break;
            case "Hard": maxTime = 90; break;
            default: maxTime = 120;
        }
        if ((size * size) / 2 > colorList.length) {
            throw new RuntimeException("Not enough colors for this board size.");
        }
        flipped = new ArrayList<>();
        remainingTime = maxTime;
        score = 0;
        initUI();
        createBoard();
        startTimer();
    }

    private void initUI() {
        frame = new JFrame("🎮 Color Memory Game - " + difficulty);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        int frameSize = Math.min(1000, 150 + size * 75);
        frame.setSize(frameSize, frameSize + 140);
        frame.setLayout(new BorderLayout());

        JPanel top = new JPanel(new GridLayout(2,1));
        top.setBackground(new Color(238,247,241));
        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.CENTER));
        row1.setBackground(top.getBackground());
        JLabel title = new JLabel("🎮 COLOR MEMORY GAME");
        title.setFont(new Font("Arial", Font.BOLD, 20));
        title.setForeground(new Color(41,128,185));
        row1.add(title);
        top.add(row1);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 6));
        row2.setBackground(top.getBackground());

        playerLabel = new JLabel("👤 " + currentPlayer.username);
        playerLabel.setFont(new Font("Arial", Font.BOLD, 14));
        row2.add(playerLabel);

        scoreLabel = new JLabel("⭐ Score: 0");
        scoreLabel.setFont(new Font("Arial", Font.BOLD, 14));
        scoreLabel.setForeground(new Color(231,76,60));
        row2.add(scoreLabel);

        timerLabel = new JLabel("⏱️ Time: " + formatTime(maxTime));
        timerLabel.setFont(new Font("Arial", Font.BOLD, 14));
        timerLabel.setForeground(new Color(46,204,113));
        row2.add(timerLabel);

        attemptsLabel = new JLabel("🎯 Attempts: 0");
        attemptsLabel.setFont(new Font("Arial", Font.BOLD, 14));
        attemptsLabel.setForeground(new Color(142,68,173));
        row2.add(attemptsLabel);

        JButton reset = new JButton("🔄 Reset");
        styleButton(reset, new Color(116,198,157));
        reset.addActionListener(e -> resetGame());
        row2.add(reset);

        pauseButton = new JButton("⏸️ Pause");
        styleButton(pauseButton, new Color(82,183,136));
        pauseButton.addActionListener(e -> togglePause());
        row2.add(pauseButton);

        JButton board = new JButton("🏆 Leaderboard");
        styleButton(board, new Color(241,196,15));
        board.addActionListener(e -> showLeaderboard());
        row2.add(board);

        top.add(row2);
        frame.add(top, BorderLayout.NORTH);

        cardPanel = new JPanel();
        cardPanel.setBackground(new Color(238,247,241));
        cardPanel.setLayout(new GridLayout(size, size, 6, 6));
        frame.add(cardPanel, BorderLayout.CENTER);

        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private void createBoard() {
        buttons = new JButton[size][size];
        List<Color> symbols = new ArrayList<>(Arrays.asList(colorList).subList(0, (size * size) / 2));
        symbols.addAll(new ArrayList<>(symbols));
        Collections.shuffle(symbols);
        cards = new Color[size][size];
        Iterator<Color> it = symbols.iterator();

        for (int i=0;i<size;i++){
            for (int j=0;j<size;j++){
                cards[i][j] = it.next();
                JButton btn = new JButton();
                btn.setBackground(COVER);
                btn.setBorderPainted(false);
                btn.setFocusable(false);
                int x=i,y=j;
                btn.addActionListener(ev -> flipCard(x,y));
                buttons[i][j] = btn;
                cardPanel.add(btn);
            }
        }
        cardPanel.revalidate();
    }

    private void flipCard(int x, int y) {
        if (gamePaused) return;
        JButton btn = buttons[x][y];
        if (!btn.isEnabled()) return;
        if (!btn.getBackground().equals(COVER)) return;
        if (flipped.size() == 2) return;

        btn.setBackground(cards[x][y]);
        flipped.add(new Point(x,y));

        if (flipped.size() == 2) {
            toggleAllButtons(false);
            new java.util.Timer().schedule(new java.util.TimerTask(){
                public void run(){
                    SwingUtilities.invokeLater(() -> checkMatch());
                }
            }, 500);
        }
    }

    private void toggleAllButtons(boolean enable) {
        for (int i=0;i<size;i++) for (int j=0;j<size;j++) {
            // keep already matched (disabled) buttons disabled unless enabling all
            if (enable) {
                if (!buttons[i][j].getBackground().equals(COVER)) {
                    // don't enable matched ones (they are disabled)
                }
                buttons[i][j].setEnabled(true);
            } else {
                buttons[i][j].setEnabled(false);
            }
        }
    }

    private void checkMatch() {
        if (flipped.size() < 2) {
            toggleAllButtons(true);
            return;
        }
        Point p1 = flipped.get(0), p2 = flipped.get(1);
        JButton b1 = buttons[p1.x][p1.y], b2 = buttons[p2.x][p2.y];

        if (cards[p1.x][p1.y].equals(cards[p2.x][p2.y])) {
            b1.setEnabled(false);
            b2.setEnabled(false);
            b1.setBorder(BorderFactory.createLineBorder(new Color(46,204,113), 3));
            b2.setBorder(BorderFactory.createLineBorder(new Color(46,204,113), 3));
            matches++;
            consecutiveMatches++;
            int base = 100;
            int timeBonus = remainingTime / 10;
            int streak = consecutiveMatches * 50;
            int pts = base + timeBonus + streak;
            score += pts;
            scoreLabel.setText("⭐ Score: " + score);
        } else {
            b1.setBackground(COVER);
            b2.setBackground(COVER);
            consecutiveMatches = 0;
            score = Math.max(0, score - 20);
            scoreLabel.setText("⭐ Score: " + score);
        }

        attempts++;
        attemptsLabel.setText("🎯 Attempts: " + attempts);
        flipped.clear();
        toggleAllButtons(true);

        if (matches == (size*size)/2) winGame();
    }

    private void startTimer() {
        timer = new java.util.Timer();
        timer.scheduleAtFixedRate(new java.util.TimerTask(){
            public void run(){
                if (!gamePaused) {
                    remainingTime--;
                    SwingUtilities.invokeLater(() -> timerLabel.setText("⏱️ Time: " + formatTime(remainingTime)));
                    if (remainingTime <= 0) {
                        timer.cancel();
                        SwingUtilities.invokeLater(() -> timeUp());
                    }
                }
            }
        }, 1000, 1000);
    }

    private String formatTime(int s) {
        int m = s/60; int sec = s%60;
        return String.format("%02d:%02d", m, sec);
    }

    private void timeUp() {
        toggleAllButtons(false);
        if (timer != null) timer.cancel();
        GameScore gs = new GameScore(score, attempts, maxTime - remainingTime, difficulty, false);
        currentPlayer.addGameScore(gs);
        database.updatePlayer(currentPlayer);
        JOptionPane.showMessageDialog(frame, "⏰ Time's Up!\nScore: " + score + "\nAttempts: " + attempts, "Game Over", JOptionPane.INFORMATION_MESSAGE);
        frame.dispose();
        SwingUtilities.invokeLater(() -> showMainMenu(currentPlayer, database));
    }

    private void togglePause() {
        gamePaused = !gamePaused;
        pauseButton.setText(gamePaused ? "▶️ Resume" : "⏸️ Pause");
        // when paused, disable board clicks (but allow resume)
        for (int i=0;i<size;i++) for (int j=0;j<size;j++) {
            if (buttons[i][j].isEnabled())
                buttons[i][j].setEnabled(!gamePaused);
        }
    }

    private void resetGame() {
        if (timer != null) { timer.cancel(); timer.purge(); }
        matches = attempts = score = consecutiveMatches = 0;
        remainingTime = maxTime;
        flipped.clear();
        attemptsLabel.setText("🎯 Attempts: 0");
        scoreLabel.setText("⭐ Score: 0");
        pauseButton.setText("⏸️ Pause");
        cardPanel.removeAll();
        createBoard();
        startTimer();
        cardPanel.revalidate();
        cardPanel.repaint();
    }

    private void winGame() {
        if (timer != null) timer.cancel();
        int bonus = remainingTime * 10;
        score += bonus;
        GameScore gs = new GameScore(score, attempts, maxTime - remainingTime, difficulty, true);
        currentPlayer.addGameScore(gs);
        database.updatePlayer(currentPlayer);
        JOptionPane.showMessageDialog(frame,
            "🎉 You Won!\nFinal Score: " + score + "\nTime Taken: " + formatTime(maxTime - remainingTime) + "\nAttempts: " + attempts + "\nBonus: +" + bonus,
            "Victory", JOptionPane.INFORMATION_MESSAGE);
        frame.dispose();
        SwingUtilities.invokeLater(() -> showMainMenu(currentPlayer, database));
    }

    private void showLeaderboard() {
        List<GameScore> top = database.getTopScores(difficulty, 10);
        StringBuilder sb = new StringBuilder();
        sb.append("🏆 TOP SCORES (").append(difficulty).append(")\n\n");
        if (top.isEmpty()) sb.append("No scores yet.\n");
        else {
            int i = 1;
            for (GameScore g : top) {
                sb.append(String.format("#%d: %d pts | Time: %s | Attempts: %d | %s\n",
                        i++, g.score, formatTime(g.timeTaken), g.attempts, g.timestamp));
            }
        }
        JOptionPane.showMessageDialog(frame, sb.toString(), "Leaderboard", JOptionPane.INFORMATION_MESSAGE);
    }

    private static void styleButton(JButton b, Color bg) {
        b.setBackground(bg);
        b.setForeground(Color.WHITE);
        b.setFont(new Font("Arial", Font.BOLD, 13));
        b.setFocusPainted(false);
    }

    // ----------------------------- Static UI screens (login/signup/menu) -----------------------------
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> showLoginScreen());
    }

    private static void showLoginScreen() {
        PlayerDatabase db = new PlayerDatabase();

        JFrame f = new JFrame("Memory Game - Login");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setSize(420, 360);
        f.setLayout(new BorderLayout());

        JPanel p = new JPanel();
        p.setBackground(Color.WHITE);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(18, 40, 18, 40));

        JLabel t = new JLabel("🎮 COLOR MEMORY GAME");
        t.setFont(new Font("Arial", Font.BOLD, 22));
        t.setForeground(new Color(41,128,185));
        t.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(t);
        p.add(Box.createRigidArea(new Dimension(0,18)));

        JTextField user = new JTextField();
        user.setMaximumSize(new Dimension(320, 36));
        user.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(Color.GRAY), "Username"));
        p.add(user);
        p.add(Box.createRigidArea(new Dimension(0,10)));

        JPasswordField pass = new JPasswordField();
        pass.setMaximumSize(new Dimension(320, 36));
        pass.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(Color.GRAY), "Password"));
        p.add(pass);
        p.add(Box.createRigidArea(new Dimension(0,14)));

        JButton login = new JButton("🔐 Login");
        styleButton(login, new Color(46,204,113));
        login.setAlignmentX(Component.CENTER_ALIGNMENT);
        login.setMaximumSize(new Dimension(320, 36));
        p.add(login);
        p.add(Box.createRigidArea(new Dimension(0,8)));

        JButton signup = new JButton("📝 Create Account");
        styleButton(signup, new Color(52,152,219));
        signup.setAlignmentX(Component.CENTER_ALIGNMENT);
        signup.setMaximumSize(new Dimension(320, 36));
        p.add(signup);

        f.add(p, BorderLayout.CENTER);
        f.setLocationRelativeTo(null);
        f.setVisible(true);

        login.addActionListener(e -> {
            String u = user.getText().trim();
            String pw = new String(pass.getPassword());
            if (u.isEmpty() || pw.isEmpty()) {
                JOptionPane.showMessageDialog(f, "Please fill both fields.");
                return;
            }
            Player pl = db.login(u, pw);
            if (pl == null) {
                JOptionPane.showMessageDialog(f, "Invalid username or password.");
                return;
            }
            f.dispose();
            showMainMenu(pl, db);
        });

        signup.addActionListener(e -> {
            f.dispose();
            showSignupScreen();
        });
    }

    private static void showSignupScreen() {
        PlayerDatabase db = new PlayerDatabase();

        JFrame f = new JFrame("Memory Game - Sign Up");
        f.setSize(420, 380);
        f.setLayout(new BorderLayout());

        JPanel p = new JPanel();
        p.setBackground(Color.WHITE);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(18, 40, 18, 40));

        JLabel t = new JLabel("Create Account");
        t.setFont(new Font("Arial", Font.BOLD, 22));
        t.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(t);
        p.add(Box.createRigidArea(new Dimension(0,18)));

        JTextField user = new JTextField();
        user.setMaximumSize(new Dimension(320, 36));
        user.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(Color.GRAY), "Username (min 3 chars)"));
        p.add(user);
        p.add(Box.createRigidArea(new Dimension(0,10)));

        JPasswordField pass = new JPasswordField();
        pass.setMaximumSize(new Dimension(320, 36));
        pass.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(Color.GRAY), "Password (min 4 chars)"));
        p.add(pass);
        p.add(Box.createRigidArea(new Dimension(0,14)));

        JButton create = new JButton("✅ Create Account");
        styleButton(create, new Color(46,204,113));
        create.setAlignmentX(Component.CENTER_ALIGNMENT);
        create.setMaximumSize(new Dimension(320, 36));
        p.add(create);
        p.add(Box.createRigidArea(new Dimension(0,8)));

        JButton back = new JButton("⬅ Back to Login");
        styleButton(back, new Color(149,165,166));
        back.setAlignmentX(Component.CENTER_ALIGNMENT);
        back.setMaximumSize(new Dimension(320, 36));
        p.add(back);

        f.add(p, BorderLayout.CENTER);
        f.setLocationRelativeTo(null);
        f.setVisible(true);

        create.addActionListener(e -> {
            String u = user.getText().trim();
            String pw = new String(pass.getPassword());
            if (u.length() < 3) {
                JOptionPane.showMessageDialog(f, "Username must be at least 3 characters.");
                return;
            }
            if (pw.length() < 4) {
                JOptionPane.showMessageDialog(f, "Password must be at least 4 characters.");
                return;
            }
            boolean ok = db.register(u, pw);
            if (!ok) {
                JOptionPane.showMessageDialog(f, "Username already exists. Choose another.");
                return;
            }
            JOptionPane.showMessageDialog(f, "Account created. Please login.");
            f.dispose();
            showLoginScreen();
        });

        back.addActionListener(e -> { f.dispose(); showLoginScreen(); });
    }

    private static void showMainMenu(Player pl, PlayerDatabase db) {
        JFrame menu = new JFrame("Memory Game - Main Menu");
        menu.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        menu.setSize(520, 560);
        menu.setLayout(new BorderLayout());

        JPanel p = new JPanel();
        p.setBackground(new Color(238,247,241));
        p.setBorder(BorderFactory.createEmptyBorder(18,26,18,26));
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));

        JLabel w = new JLabel("Welcome, " + pl.username + " 👋");
        w.setFont(new Font("Arial", Font.BOLD, 22));
        w.setForeground(new Color(41,128,185));
        w.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(w);
        p.add(Box.createRigidArea(new Dimension(0,12)));

        JLabel stats = new JLabel("Games Played: " + pl.totalGamesPlayed + "   |   Wins: " + pl.totalWins + "   |   Best Score: " + pl.getBestScore());
        stats.setFont(new Font("Arial", Font.PLAIN, 14));
        stats.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(stats);
        p.add(Box.createRigidArea(new Dimension(0,18)));

        JLabel choose = new JLabel("Choose Difficulty");
        choose.setFont(new Font("Arial", Font.BOLD, 16));
        choose.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(choose);
        p.add(Box.createRigidArea(new Dimension(0,12)));

        JButton easy = new JButton("🟢 Easy (4x4) - 3 min");
        styleButton(easy, new Color(46,204,113));
        easy.setMaximumSize(new Dimension(380, 40));
        easy.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(easy);
        p.add(Box.createRigidArea(new Dimension(0,10)));

        JButton med = new JButton("🟡 Medium (6x6) - 2 min");
        styleButton(med, new Color(241,196,15));
        med.setMaximumSize(new Dimension(380, 40));
        med.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(med);
        p.add(Box.createRigidArea(new Dimension(0,10)));

        JButton hard = new JButton("🔴 Hard (8x8) - 1.5 min");
        styleButton(hard, new Color(231,76,60));
        hard.setMaximumSize(new Dimension(380, 40));
        hard.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(hard);
        p.add(Box.createRigidArea(new Dimension(0,20)));

        JButton profile = new JButton("👤 View Profile");
        styleButton(profile, new Color(52,152,219));
        profile.setMaximumSize(new Dimension(380, 40));
        profile.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(profile);
        p.add(Box.createRigidArea(new Dimension(0,10)));

        JButton logout = new JButton("🔓 Logout");
        styleButton(logout, new Color(149,165,166));
        logout.setMaximumSize(new Dimension(380, 40));
        logout.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(logout);

        menu.add(p, BorderLayout.CENTER);
        menu.setLocationRelativeTo(null);
        menu.setVisible(true);

        easy.addActionListener(e -> { menu.dispose(); new MemoryGameFull(pl, db, 4, "Easy"); });
        med.addActionListener(e -> { menu.dispose(); new MemoryGameFull(pl, db, 6, "Medium"); });
        hard.addActionListener(e -> { menu.dispose(); new MemoryGameFull(pl, db, 8, "Hard"); });

        profile.addActionListener(e -> {
            StringBuilder sb = new StringBuilder();
            sb.append("Username: ").append(pl.username).append("\n");
            sb.append("Games Played: ").append(pl.totalGamesPlayed).append("\n");
            sb.append("Wins: ").append(pl.totalWins).append("\n");
            sb.append("Best Score: ").append(pl.getBestScore()).append("\n\n");
            sb.append("Recent Scores:\n");
            List<GameScore> sc = pl.scores;
            if (sc.isEmpty()) sb.append("No games yet.");
            else {
                int last = Math.min(sc.size(), 8);
                for (int i = sc.size()-1; i >= sc.size()-last; i--) {
                    GameScore g = sc.get(i);
                    sb.append(String.format("%s | %s | Score:%d | Attempts:%d\n", g.timestamp, g.difficulty, g.score, g.attempts));
                }
            }
            JOptionPane.showMessageDialog(menu, sb.toString(), "Profile", JOptionPane.INFORMATION_MESSAGE);
        });

        logout.addActionListener(e -> { menu.dispose(); showLoginScreen(); });
    }
}
