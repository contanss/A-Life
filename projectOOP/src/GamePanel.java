import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.Random;
import java.util.ArrayList;
import java.net.URL;
import java.io.File;

public class GamePanel extends JPanel implements KeyListener, ActionListener {
    private static final int COLS = 100, ROWS = 80, TILE = 48;
    private static final int EMPTY = 0, DEAD_TREE = 1, ROCK = 2, CHEST = 3,
            COIN = 4, HOUSE = 5, VILLAGER = 6, TREE = 7;

    private int[][] objects = new int[ROWS][COLS];
    private boolean[][] living = new boolean[ROWS][COLS];
    private int[][] decoration = new int[ROWS][COLS];
    private int[][] oreGrade = new int[ROWS][COLS];
    private int[][] owner = new int[ROWS][COLS];
    private boolean[][] searched = new boolean[ROWS][COLS];

    private int playerX = 50;
    private int playerY = 40;
    private int previousX = playerX;
    private int previousY = playerY;
    private int moveFrame = 0;
    private int facingX = 0;
    private int facingY = 1;
    private int wood = 0;
    private int stone = 0;
    private int ore = 0;
    private int gold = 0;
    private int restoredTiles = 0;
    private int[] questStatus = { 0, 0, 0 };
    private boolean upPressed;
    private boolean downPressed;
    private boolean leftPressed;
    private boolean rightPressed;
    private boolean showMap;
    private boolean mapKeyPressed = false;
    private boolean moving = false;
    private String message = "Walk to bring the wilderness back to life. Find Mira nearby!";
    private String[] names = { "Mira", "Rowan", "Sage" };
    private String[] goals = { "Gather 5 wood", "Gather 3 ore", "Restore 60 tiles" };
    private int[] villagerX = { 53, 26, 75 }, villagerY = { 40, 20, 62 };
    private Random random = new Random(417);
    private Timer gameTimer;

    private Image[][] playerImages = new Image[4][3];
    private Image[] villagerImages = new Image[3];
    private Image[] objectImages = new Image[8];
    private Image[] groundImages = new Image[4];
    private Image[] flowerImages = new Image[3];
    private Image[] itemImages = new Image[4];
    private Image grassTuft, openChest, searchedHouse;

    private int playerHealth = 100;
    private int boltCooldown = 0;
    private int lifeCooldown = 0;
    private int burstCooldown = 0;
    private int invincible = 0;
    private int combatTick = 0;
    private int defeated = 0;
    private int[][] corruption = new int[ROWS][COLS];
    private Random combatRandom = new Random(992);
    private ArrayList<Enemy> enemies = new ArrayList<Enemy>();
    private ArrayList<Bolt> bolts = new ArrayList<Bolt>();
    private ArrayList<SpellEffect> effects = new ArrayList<SpellEffect>();
    private Image[] corruptionImages = new Image[3];
    private Image boltImage;

    public GamePanel() {
        loadAssets();
        setPreferredSize(new Dimension(1000, 680));
        setFocusable(true);
        addKeyListener(this);
        setBackground(new Color(30, 32, 30));
        createWorld();
        createEnemies();
        restore(playerX, playerY);
        gameTimer = new Timer(30, this);
    }

    public void startGame() {
        requestFocusInWindow();
        gameTimer.start();
    }

    public void clearMovementKeys() {
        upPressed = false;
        downPressed = false;
        leftPressed = false;
        rightPressed = false;
        mapKeyPressed = false;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (!showMap) {
            updateCombat();
            movePlayer();
        }
        repaint();
    }

    private void createWorld() {
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < COLS; x++) {
                decoration[y][x] = random.nextInt(100);
                oreGrade[y][x] = random.nextInt(4);
                int r = random.nextInt(1000);
                if (r < 37) objects[y][x] = DEAD_TREE;
                else if (r < 65) objects[y][x] = ROCK;
                else if (r < 74) objects[y][x] = COIN;
                else if (r < 78) objects[y][x] = CHEST;
                else if (r < 80) objects[y][x] = HOUSE;
            }
        }
        for (int n = 0; n < 3; n++) {
            int x = villagerX[n], y = villagerY[n];
            for (int dy = -4; dy <= 4; dy++)
                for (int dx = -5; dx <= 5; dx++) objects[y + dy][x + dx] = EMPTY;
            objects[y][x] = VILLAGER;
            owner[y][x] = n;
            objects[y - 2][x + 2] = HOUSE;
            objects[y + 3][x - 2] = HOUSE;
            objects[y + 2][x + 3] = CHEST;
            objects[y - 2][x - 3] = DEAD_TREE;
            objects[y + 2][x - 4] = DEAD_TREE;
            objects[y - 3][x + 4] = ROCK;
            oreGrade[y - 3][x + 4] = 0;
            objects[y + 3][x + 4] = COIN;
        }
        objects[38][48] = DEAD_TREE;
        objects[42][49] = DEAD_TREE;
        objects[37][51] = ROCK;
        oreGrade[37][51] = 0;
        objects[41][51] = COIN;
        objects[40][47] = CHEST;
        objects[40][50] = EMPTY;
    }

    private boolean inWorld(int x, int y) {
        return x >= 0 && x < COLS && y >= 0 && y < ROWS;
    }

    private void restore(int x, int y) {
        corruption[y][x] = 0;
        if (!living[y][x]) {
            living[y][x] = true;
            restoredTiles++;
            if (restoredTiles == 60) message = "60 tiles restored! Sage has a reward if you accept the quest.";
        }
    }

    private boolean passable(int x, int y) {
        if (!inWorld(x, y)) return false;
        return objects[y][x] == EMPTY || objects[y][x] == COIN;
    }

    private void movePlayer() {
        if (moving) {
            moveFrame++;
            if (moveFrame >= 4) {
                moving = false;
                restore(playerX, playerY);
                if (objects[playerY][playerX] == COIN) {
                    objects[playerY][playerX] = EMPTY;
                    gold++;
                    message = "Collected 1 gold coin.";
                }
                int[] treeX = { -1, 1, 0, 0 };
                int[] treeY = { 0, 0, -1, 1 };
                for (int i = 0; i < 4; i++) {
                    int x = playerX + treeX[i];
                    int y = playerY + treeY[i];
                    if (inWorld(x, y) && objects[y][x] == DEAD_TREE && decoration[y][x] < 28) {
                        objects[y][x] = TREE;
                        restore(x, y);
                    }
                }
            }
            return;
        }
        int dx = 0, dy = 0;
        if (upPressed) dy = -1;
        else if (downPressed) dy = 1;
        else if (leftPressed) dx = -1;
        else if (rightPressed) dx = 1;
        if (dx == 0 && dy == 0) return;
        facingX = dx;
        facingY = dy;
        if (passable(playerX + dx, playerY + dy) && enemyAt(playerX + dx, playerY + dy) == null) {
            previousX = playerX;
            previousY = playerY;
            playerX += dx;
            playerY += dy;
            moveFrame = 0;
            moving = true;
        }
    }

    private Point target(boolean onlyVillager) {
        int[] dx = { facingX, -1, 1, 0, 0 };
        int[] dy = { facingY, 0, 0, -1, 1 };
        for (int i = 0; i < dx.length; i++) {
            int x = playerX + dx[i], y = playerY + dy[i];
            if (!inWorld(x, y)) continue;
            int type = objects[y][x];
            if (onlyVillager) {
                if (type == VILLAGER) {
                    return new Point(x, y);
                }
            } else {
                if (type != EMPTY && type != COIN) {
                    return new Point(x, y);
                }
            }
        }
        return null;
    }

    private void interact() {
        if (moving || showMap) return;
        Point p = target(false);
        if (p == null) {
            message = "Move next to a tree, rock, chest, house or villager.";
            return;
        }
        int x = p.x, y = p.y;
        switch (objects[y][x]) {
            case DEAD_TREE:
                wood += 2;
                objects[y][x] = EMPTY;
                restore(x, y);
                message = "Gathered 2 wood from the dead tree.";
                break;
            case TREE:
                wood++;
                objects[y][x] = EMPTY;
                message = "Gathered 1 wood from the living tree.";
                break;
            case ROCK:
                stone += 2;
                if (oreGrade[y][x] < 2) {
                    ore++;
                    message = "Mined 2 stone and 1 ore!";
                } else message = "Mined 2 stone. No ore in this rock.";
                objects[y][x] = EMPTY;
                break;
            case CHEST:
                if (searched[y][x]) message = "This chest has already been opened.";
                else {
                    gold += 8;
                    wood += 2;
                    ore++;
                    searched[y][x] = true;
                    message = "Chest opened: 8 gold, 2 wood and 1 ore!";
                }
                break;
            case HOUSE:
                if (searched[y][x]) message = "The abandoned house is empty now.";
                else {
                    searched[y][x] = true;
                    wood += 3;
                    stone += 2;
                    gold += 4;
                    message = "Searched the house: 3 wood, 2 stone and 4 gold.";
                }
                break;
            case VILLAGER:
                talk(owner[y][x]);
                break;
        }
    }

    private void talk(int n) {
        if (questStatus[n] == 0) {
            questStatus[n] = 1;
            if (n == 0) message = "Mira: Please bring me 5 wood to rebuild our village.";
            else if (n == 1) message = "Rowan: Find 3 ore for my tools. Try mining rocks.";
            else message = "Sage: Bring life back to 60 tiles. The land needs you!";
        } else if (questStatus[n] == 2) {
            message = names[n] + ": Thank you, traveler! Press T to trade.";
        } else {
            int amount;
            int needed;
            int reward;
            if (n == 0) {
                amount = wood;
                needed = 5;
                reward = 15;
            } else if (n == 1) {
                amount = ore;
                needed = 3;
                reward = 20;
            } else {
                amount = restoredTiles;
                needed = 60;
                reward = 30;
            }
            if (amount < needed) {
                message = names[n] + ": " + goals[n] + " (" + amount + "/" + needed + ").";
            } else {
                if (n == 0) {
                    wood -= 5;
                } else if (n == 1) {
                    ore -= 3;
                }
                gold += reward;
                questStatus[n] = 2;
                message = names[n] + ": Mission complete! You earned " + reward + " gold.";
                if (questStatus[0] == 2 && questStatus[1] == 2 && questStatus[2] == 2)
                    message = "All missions complete! You are the Keeper of Life. Keep exploring!";
            }
        }
    }

    private void trade() {
        if (moving || showMap) return;
        Point p = target(true);
        if (p == null) {
            message = "Stand next to a villager to trade.";
            return;
        }
        int n = owner[p.y][p.x];
        if (n == 0 && wood >= 2) {
            wood -= 2;
            gold += 4;
            message = "Mira: 2 wood traded for 4 gold.";
        } else if (n == 1 && stone >= 2) {
            stone -= 2;
            gold += 3;
            message = "Rowan: 2 stone traded for 3 gold.";
        } else if (n == 2 && gold >= 6) {
            gold -= 6;
            ore++;
            message = "Sage: 6 gold traded for 1 ore.";
        } else if (n == 0) {
            message = "Mira wants 2 wood for 4 gold.";
        } else if (n == 1) {
            message = "Rowan wants 2 stone for 3 gold.";
        } else {
            message = "Sage wants 6 gold for 1 ore.";
        }
    }



    private int distance(int x1, int y1, int x2, int y2) {
        return Math.abs(x1 - x2) + Math.abs(y1 - y2);
    }

    private boolean safeTile(int x, int y) {
        if (distance(x, y, 50, 40) <= 4) return true;
        for (int i = 0; i < 3; i++)
            if (distance(x, y, villagerX[i], villagerY[i]) <= 3) return true;
        return false;
    }

    private Enemy enemyAt(int x, int y) {
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (e.x == x && e.y == y && e.health > 0) {
                return e;
            }
        }
        return null;
    }

    private void spawnNear(int type, int cx, int cy) {
        for (int r = 0; r <= 4; r++)
            for (int y = cy - r; y <= cy + r; y++)
                for (int x = cx - r; x <= cx + r; x++)
                    if (inWorld(x, y) && objects[y][x] == EMPTY && !safeTile(x, y)
                            && enemyAt(x, y) == null) {
                        enemies.add(new Enemy(type, x, y));
                        return;
                    }
    }

    private void createEnemies() {
        spawnNear(Enemy.FIRE_WOLF, 44, 40);
        spawnNear(Enemy.TOXIN_SLUG, 58, 44);
        spawnNear(Enemy.SMOKY_VULTURE, 50, 34);
        for (int i = 0; i < 36; i++) {
            int x = 5 + combatRandom.nextInt(COLS - 10);
            int y = 5 + combatRandom.nextInt(ROWS - 10);
            if (distance(x, y, 50, 40) > 12) spawnNear(i % 3, x, y);
        }
    }

    private void damageLand(int x, int y, int kind) {
        if (!inWorld(x, y) || safeTile(x, y) || (x == playerX && y == playerY)) return;
        int object = objects[y][x];
        if (object != EMPTY && object != COIN && object != TREE && object != DEAD_TREE) return;
        if (living[y][x]) {
            living[y][x] = false;
            restoredTiles--;
        }
        if (object == TREE) objects[y][x] = DEAD_TREE;
        corruption[y][x] = kind;
    }

    private boolean enemyStep(Enemy e, int dx, int dy) {
        int x = e.x + dx, y = e.y + dy;
        if ((dx == 0 && dy == 0) || !passable(x, y) || safeTile(x, y)
                || (x == playerX && y == playerY) || enemyAt(x, y) != null) return false;
        e.x = x;
        e.y = y;
        if (dx != 0) e.facing = dx;
        return true;
    }

    private int directionOf(int value) {
        if (value < 0) {
            return -1;
        }
        if (value > 0) {
            return 1;
        }
        return 0;
    }

    private void moveEnemy(Enemy e) {
        int dx = playerX - e.x, dy = playerY - e.y;
        int chaseRange = 6;
        if (e.type == Enemy.SMOKY_VULTURE) {
            chaseRange = 8;
        }
        if (distance(playerX, playerY, e.x, e.y) <= chaseRange && !safeTile(playerX, playerY)) {
            if (Math.abs(dx) >= Math.abs(dy)) {
                if (!enemyStep(e, directionOf(dx), 0)) enemyStep(e, 0, directionOf(dy));
            } else if (!enemyStep(e, 0, directionOf(dy))) enemyStep(e, directionOf(dx), 0);
        } else {
            int dir = combatRandom.nextInt(4);
            int stepX = 0;
            int stepY = 0;
            if (dir == 0) {
                stepX = -1;
            } else if (dir == 1) {
                stepX = 1;
            } else if (dir == 2) {
                stepY = -1;
            } else {
                stepY = 1;
            }
            enemyStep(e, stepX, stepY);
        }
        damageLand(e.x, e.y, e.type + 1);
        if (e.type == Enemy.SMOKY_VULTURE) {
            damageLand(e.x - 1, e.y, 3);
            damageLand(e.x + 1, e.y, 3);
            damageLand(e.x, e.y - 1, 3);
            damageLand(e.x, e.y + 1, 3);
        }
        if (e.type == Enemy.FIRE_WOLF) {
            int[] dxs = { -1, 1, 0, 0 }, dys = { 0, 0, -1, 1 };
            for (int i = 0; i < 4; i++) {
                int x = e.x + dxs[i], y = e.y + dys[i];
                if (inWorld(x, y) && objects[y][x] == TREE) damageLand(x, y, 1);
            }
        }
    }

    private void harmPlayer(int damage, String attacker) {
        if (invincible > 0 || safeTile(playerX, playerY)) return;
        playerHealth = Math.max(0, playerHealth - damage);
        invincible = 22;
        message = attacker + " hit you! -" + damage + " HP";
        if (playerHealth == 0) {
            playerX = 50;
            playerY = 40;
            previousX = playerX;
            previousY = playerY;
            moving = false;
            moveFrame = 0;
            upPressed = downPressed = leftPressed = rightPressed = false;
            bolts.clear();
            effects.clear();
            playerHealth = 100;
            restore(playerX, playerY);
            message = "You were revived at the starting village. Your progress is safe.";
        }
    }

    private void damageEnemy(Enemy e, int damage) {
        e.health -= damage;
        e.hitFlash = 6;
        if (e.health > 0) message = e.name + " hit! " + e.health + " HP left.";
        else {
            gold += e.goldReward;
            defeated++;
            message = e.name + " defeated! +" + e.goldReward + " gold.";
        }
    }

    private void shoot() {
        if (showMap || boltCooldown > 0) return;
        double x = playerX + 0.5;
        double y = playerY + 0.5;
        if (moving) {
            double t = moveFrame / 4.0;
            x = previousX + (playerX - previousX) * t + 0.5;
            y = previousY + (playerY - previousY) * t + 0.5;
        }
        bolts.add(new Bolt(x, y, facingX, facingY));
        boltCooldown = 12;
        message = "Arcane bolt!";
    }

    private void castLife() {
        if (showMap || lifeCooldown > 0) return;
        int radius = 5, before = restoredTiles;
        for (int y = playerY - radius; y <= playerY + radius; y++)
            for (int x = playerX - radius; x <= playerX + radius; x++) {
                int dx = x - playerX, dy = y - playerY;
                if (!inWorld(x, y) || dx * dx + dy * dy > radius * radius) continue;
                restore(x, y);
                if (objects[y][x] == DEAD_TREE) objects[y][x] = TREE;
            }
        effects.add(new SpellEffect(playerX, playerY, radius, 0));
        lifeCooldown = 100;
        message = "Life bloom! " + (restoredTiles - before) + " tiles restored. Corruption cleansed.";
    }

    private void castBurst() {
        if (showMap || burstCooldown > 0) return;
        int radius = 5, hits = 0;
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            int dx = e.x - playerX, dy = e.y - playerY;
            if (dx * dx + dy * dy <= radius * radius) {
                damageEnemy(e, 3);
                hits++;
            }
        }
        removeDeadEnemies();
        effects.add(new SpellEffect(playerX, playerY, radius, 1));
        burstCooldown = 75;
        message = "Arcane burst! " + hits + " enemies hit.";
    }

    private void removeDeadEnemies() {
        for (int i = enemies.size() - 1; i >= 0; i--) {
            if (enemies.get(i).health <= 0) {
                enemies.remove(i);
            }
        }
    }

    private void updateCombat() {
        combatTick++;
        if (boltCooldown > 0) boltCooldown--;
        if (lifeCooldown > 0) lifeCooldown--;
        if (burstCooldown > 0) burstCooldown--;
        if (invincible > 0) invincible--;
        updateSpellEffects();
        moveBolts();
        moveEnemies();
        recoverHealth();
    }

    private void updateSpellEffects() {
        for (int i = effects.size() - 1; i >= 0; i--) {
            SpellEffect effect = effects.get(i);
            effect.life--;
            if (effect.life <= 0) {
                effects.remove(i);
            }
        }
    }

    private void moveBolts() {
        for (int i = bolts.size() - 1; i >= 0; i--) {
            Bolt b = bolts.get(i);
            b.x += b.dx * 0.4;
            b.y += b.dy * 0.4;
            b.remaining -= 0.4;
            int x = (int)Math.floor(b.x), y = (int)Math.floor(b.y);
            if (!inWorld(x, y) || !passable(x, y) || b.remaining <= 0.0001) {
                bolts.remove(i);
                continue;
            }
            Enemy e = enemyAt(x, y);
            if (e != null) {
                damageEnemy(e, 2);
                bolts.remove(i);
            }
        }
        removeDeadEnemies();
    }

    private void moveEnemies() {
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (e.hitFlash > 0) e.hitFlash--;
            if (distance(e.x, e.y, playerX, playerY) > 13) continue;
            if (combatTick % e.moveDelay == 0) moveEnemy(e);
            if (distance(e.x, e.y, playerX, playerY) <= 1)
                harmPlayer(e.damage, e.name);
        }
    }

    private void recoverHealth() {
        if (safeTile(playerX, playerY) && playerHealth < 100 && combatTick % 20 == 0) playerHealth++;
    }

    private void drawCombat(Graphics2D g, int camX, int camY, int w, int h) {
        for (int i = 0; i < effects.size(); i++) {
            SpellEffect e = effects.get(i);
            int cx = e.x * TILE - camX + TILE / 2, cy = e.y * TILE - camY + TILE / 2;
            int radius = (e.radius * TILE + TILE / 2) * (24 - e.life) / 24;
            Color c;
            Color border;
            if (e.kind == 0) {
                c = new Color(120, 245, 125, Math.min(75, e.life * 4));
                border = new Color(165, 255, 170, Math.min(220, e.life * 11));
            } else {
                c = new Color(176, 142, 254, Math.min(85, e.life * 4));
                border = new Color(221, 185, 255, Math.min(220, e.life * 11));
            }
            g.setColor(c);
            g.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);
            g.setColor(border);
            g.setStroke(new BasicStroke(3));
            g.drawOval(cx - radius, cy - radius, radius * 2, radius * 2);
            g.setStroke(new BasicStroke(1));
        }
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            int sx = e.x * TILE - camX, sy = e.y * TILE - camY;
            if (sx < -TILE || sy < -TILE || sx > w || sy > h) continue;
            Image image = e.currentImage(combatTick);
            if (e.facing == 1) g.drawImage(image, sx + 50, sy, -50, 50, this);
            else g.drawImage(image, sx, sy, 50, 50, this);
            rect(g, 0x352529, sx + 8, sy + 2, 32, 4);
            rect(g, 0xe86b58, sx + 8, sy + 2, 32 * e.health / e.maxHealth, 4);
            if (e.hitFlash > 0) {
                color(g, 0xffc877);
                g.drawRect(sx + 2, sy + 2, TILE - 4, TILE - 4);
            }
            g.setFont(new Font("Dialog", Font.BOLD, 10));
            color(g, 0x301f22);
            g.fillRect(sx - 9, sy - 10, 66, 13);
            color(g, 0xffc99e);
            String label = "VULTURE";
            if (e.type == Enemy.FIRE_WOLF) {
                label = "FIRE WOLF";
            } else if (e.type == Enemy.TOXIN_SLUG) {
                label = "TOXIN SLUG";
            }
            g.drawString(label, sx - 6, sy);
        }
        for (int i = 0; i < bolts.size(); i++) {
            Bolt b = bolts.get(i);
            int sx = (int)(b.x * TILE) - camX - 13, sy = (int)(b.y * TILE) - camY - 13;
            g.drawImage(boltImage, sx, sy, 26, 26, this);
        }
    }

    private void drawCombatHUD(Graphics2D g, int w, int viewH) {
        int x = w - 250;
        g.setFont(new Font("Dialog", Font.BOLD, 13));
        color(g, 0xffbca4);
        g.drawString("HP " + playerHealth + "/100", x, viewH + 15);
        rect(g, 0x493333, x + 89, viewH + 5, 135, 9);
        rect(g, 0xd96b58, x + 89, viewH + 5, 135 * playerHealth / 100, 9);
        g.setFont(new Font("Dialog", Font.PLAIN, 11));
        color(g, 0xb6dacb);
        g.drawString("Bolt " + ready(boltCooldown) + "   Life " + ready(lifeCooldown)
                +"   Burst " + ready(burstCooldown), x, viewH + 31);
    }

    private String ready(int cooldown) {
        if (cooldown == 0) {
            return "OK";
        }
        int seconds = (cooldown * 30 + 999) / 1000;
        return seconds + "s";
    }

    static Image loadImage(String name) {
        String path = "assets/" + name + ".png";
        URL resource = GamePanel.class.getResource("/" + path);
        ImageIcon icon;
        if (resource != null) {
            icon = new ImageIcon(resource);
        } else {
            File file = new File(path);
            if (!file.isFile()) {
                file = new File("../" + path);
            }
            if (!file.isFile()) {
                file = new File("projectOOP/" + path);
            }
            icon = new ImageIcon(file.getPath());
        }
        if (icon.getImageLoadStatus() != MediaTracker.COMPLETE) {
            throw new IllegalStateException("Cannot load " + path
                    + ". Extract the whole ZIP and run inside the project folder.");
        }
        Image image = icon.getImage();
        BufferedImage sprite = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = sprite.createGraphics();
        graphics.setComposite(AlphaComposite.Src);
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        return sprite;
    }

    private void loadAssets() {
        String[] direction = { "down", "up", "left", "right" };
        String[] pose = { "idle", "walk_1", "walk_2" };
        for (int d = 0; d < 4; d++)
            for (int f = 0; f < 3; f++)
                playerImages[d][f] = loadImage("player/" + direction[d] + "_" + pose[f]);

        villagerImages[0] = loadImage("villagers/mira");
        villagerImages[1] = loadImage("villagers/rowan");
        villagerImages[2] = loadImage("villagers/sage");

        objectImages[DEAD_TREE] = loadImage("world/dead_tree");
        objectImages[ROCK] = loadImage("world/rock");
        objectImages[CHEST] = loadImage("world/chest_closed");
        objectImages[COIN] = loadImage("world/gold_coin");
        objectImages[HOUSE] = loadImage("world/house");
        objectImages[TREE] = loadImage("world/tree");
        openChest = loadImage("world/chest_open");
        searchedHouse = loadImage("world/house_searched");

        groundImages[0] = loadImage("terrain/barren_1");
        groundImages[1] = loadImage("terrain/barren_2");
        groundImages[2] = loadImage("terrain/grass_1");
        groundImages[3] = loadImage("terrain/grass_2");
        grassTuft = loadImage("terrain/grass_tuft");
        flowerImages[0] = loadImage("terrain/flower_yellow");
        flowerImages[1] = loadImage("terrain/flower_pink");
        flowerImages[2] = loadImage("terrain/flower_purple");

        itemImages[0] = loadImage("items/wood");
        itemImages[1] = loadImage("items/stone");
        itemImages[2] = loadImage("items/ore");
        itemImages[3] = objectImages[COIN];

        corruptionImages[0] = loadImage("magic/burned");
        corruptionImages[1] = loadImage("magic/poisoned");
        corruptionImages[2] = loadImage("magic/smoked");
        boltImage = loadImage("magic/arcane_bolt");
    }

    private void color(Graphics2D g, int c) {
        g.setColor(new Color(c));
    }
    private void rect(Graphics2D g, int c, int x, int y, int w, int h) {
        color(g, c);
        g.fillRect(x, y, w, h);
    }
    private void ground(Graphics2D g, int x, int y, int sx, int sy) {
        int d = decoration[y][x];
        boolean green = living[y][x];
        int base = 0;
        if (green) {
            base = 2;
        }
        if (d % 3 != 0) {
            base++;
        }
        g.drawImage(groundImages[base], sx, sy, TILE, TILE, this);
        if (corruption[y][x] > 0)
            g.drawImage(corruptionImages[corruption[y][x] - 1], sx, sy, TILE, TILE, this);
        if (green) {
            for (int i = 0; i < 4; i++) {
                int a = sx + 2 + (d * 3 + i * 13) % 31;
                int b = sy + 3 + (d * 5 + i * 19) % 29;
                g.drawImage(grassTuft, a, b, 32, 32, this);
            }
            if (d < 35) g.drawImage(flowerImages[d % 3], sx + 20, sy + 11, 48, 48, this);
        }
    }

    private void sprite(Graphics2D g, int type, int sx, int sy, boolean used, int n) {
        Image image = objectImages[type];
        if (type == VILLAGER) image = villagerImages[n];
        if (type == CHEST && used) image = openChest;
        if (type == HOUSE && used) image = searchedHouse;
        if (type == HOUSE || type == TREE || type == DEAD_TREE) {
            g.drawImage(image, sx, sy, 96, 96, this);
        } else {
            g.drawImage(image, sx, sy, TILE, TILE, this);
        }
    }

    private Image playerSprite() {
        int direction = 0;
        if (facingY == -1) {
            direction = 1;
        } else if (facingX == -1) {
            direction = 2;
        } else if (facingX == 1) {
            direction = 3;
        }
        int pose = 0;
        if (moving && moveFrame == 1) {
            pose = 1;
        } else if (moving && moveFrame == 3) {
            pose = 2;
        }
        return playerImages[direction][pose];
    }

    @Override
    public void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        int w = getWidth(), h = getHeight();
        int hud = 118, viewH = Math.max(1, h - hud);
        double t = 1;
        if (moving) {
            t = moveFrame / 4.0;
        }
        double playerDrawX = (previousX + (playerX - previousX) * t) * TILE;
        double playerDrawY = (previousY + (playerY - previousY) * t) * TILE;
        if (!moving) {
            playerDrawX = playerX * TILE;
            playerDrawY = playerY * TILE;
        }
        int camX = Math.max(0, Math.min(COLS * TILE - w, (int)playerDrawX - w / 2 + TILE / 2));
        int camY = Math.max(0, Math.min(ROWS * TILE - viewH, (int)playerDrawY - viewH / 2 + TILE / 2));
        drawWorld(g, camX, camY, w, viewH);
        drawCombat(g, camX, camY, w, viewH);
        drawPlayer(g, playerDrawX, playerDrawY, camX, camY);
        drawInteractionTarget(g, camX, camY);
        g.setClip(null);
        drawHUD(g, w, viewH, hud);
        drawWorldMap(g, w, h);
        g.dispose();
    }

    private void drawWorld(Graphics2D g, int camX, int camY, int w, int viewH) {
        g.setClip(0, 0, w, viewH);
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < COLS; x++) {
                int sx = x * TILE - camX;
                int sy = y * TILE - camY;
                ground(g, x, y, sx, sy);
            }
        }
        for (int y = camY / TILE; y < Math.min(ROWS, (camY + viewH) / TILE + 1); y++) {
            for (int x = camX / TILE; x < Math.min(COLS, (camX + w) / TILE + 1); x++) {
                int sx = x * TILE - camX, sy = y * TILE - camY;
                if (objects[y][x] != EMPTY) {
                    sprite(g, objects[y][x], sx, sy, searched[y][x], owner[y][x]);
                    if (objects[y][x] == VILLAGER) {
                        int n = owner[y][x];
                        rect(g, 0x302a24, sx + 4, sy - 9, 40, 16);
                        String villagerLabel = names[n];
                        if (questStatus[n] == 2) {
                            color(g, 0xc1d9ac);
                            villagerLabel = "DONE";
                        } else {
                            color(g, 0xffd47c);
                        }
                        g.setFont(new Font("Dialog", Font.BOLD, 11));
                        g.drawString(villagerLabel, sx + 7, sy + 3);
                    }
                }
            }
        }
    }

    private void drawPlayer(Graphics2D g, double playerDrawX, double playerDrawY, int camX, int camY) {
        g.drawImage(playerSprite(), (int)playerDrawX - camX, (int)playerDrawY - camY, TILE, TILE, this);
        if (invincible > 0 && combatTick % 6 < 3) {
            color(g, 0xffb9a4);
            g.drawRect((int)playerDrawX - camX + 9, (int)playerDrawY - camY + 6, TILE - 18, TILE - 12);
        }
    }

    private void drawInteractionTarget(Graphics2D g, int camX, int camY) {
        Point target = target(false);
        if (target != null && !moving) {
            color(g, 0xffde8d);
            g.drawRect(target.x * TILE - camX + 1, target.y * TILE - camY + 1, TILE - 3, TILE - 3);
        }
    }

    private void drawHUD(Graphics2D g, int w, int viewH, int hud) {
        rect(g, 0x262c25, 12, 12, 240, 65);
        color(g, 0xf2d89c);
        g.setFont(new Font("Dialog", Font.BOLD, 19));
        g.drawString("A LIFE", 24, 36);
        color(g, 0xd1d4c0);
        g.setFont(new Font("Dialog", Font.PLAIN, 12));
        g.drawString("Life restored: " + restoredTiles + " / " + COLS * ROWS, 24, 56);
        rect(g, 0x1b201a, 24, 63, 212, 5);
        rect(g, 0x86bb65, 24, 63, Math.max(1, 212 * restoredTiles / (COLS * ROWS)), 5);
        drawMap(g, w - 164, 12, 150, 120);
        rect(g, 0x282d26, 0, viewH, w, hud);
        rect(g, 0x87926c, 0, viewH, w, 2);
        g.setFont(new Font("Dialog", Font.BOLD, 16));
        color(g, 0xf2ddaf);
        String[] inventory = { "Wood " + wood, "Stone " + stone, "Ore " + ore, "Gold " + gold };
        for (int i = 0; i < 4; i++) {
            g.drawImage(itemImages[i], 18 + i * 135, viewH + 6, 24, 24, this);
            g.drawString(inventory[i], 47 + i * 135, viewH + 24);
        }
        drawCombatHUD(g, w, viewH);
        g.setFont(new Font("Dialog", Font.PLAIN, 14));
        color(g, 0xefeee0);
        g.drawString(message, 18, viewH + 48);
        color(g, 0xb9cda6);
        g.setFont(new Font("Dialog", Font.PLAIN, 12));
        String questText = "MISSIONS: ";
        for (int i = 0; i < 3; i++) {
            int count;
            int max;
            if (i == 0) {
                count = wood;
                max = 5;
            } else if (i == 1) {
                count = ore;
                max = 3;
            } else {
                count = restoredTiles;
                max = 60;
            }
            questText += names[i] + ": ";
            if (questStatus[i] == 0) {
                questText += "not started";
            } else if (questStatus[i] == 2) {
                questText += "complete";
            } else {
                questText += goals[i] + " (" + Math.min(count, max) + "/" + max + ")";
            }
            if (i != 2) {
                questText += "   |   ";
            }
        }
        g.drawString(questText, 18, viewH + 70);
        color(g, 0xc3c1b2);
        g.drawString("WASD / Arrows: Walk     E: Interact / Talk     T: Trade     M: World map", 18, viewH + 91);
        color(g, 0xa9e0d1);
        g.drawString("SPACE: Bolt     Q: Life bloom     R: Arcane burst     Defeated: " + defeated, 18, viewH + 111);
    }

    private void drawWorldMap(Graphics2D g, int w, int h) {
        if (showMap) {
            int mw = Math.min(w - 80, 640), mh = mw * ROWS / COLS;
            if (mh > h - 100) {
                mh = h - 100;
                mw = mh * COLS / ROWS;
            }
            int mx = (w - mw) / 2, my = (h - mh) / 2;
            g.setColor(new Color(14, 19, 14, 210));
            g.fillRect(0, 0, w, h);
            drawMap(g, mx, my, mw, mh);
            color(g, 0xffe6b8);
            g.setFont(new Font("Dialog", Font.BOLD, 17));
            g.drawString("WORLD MAP - Press M to close", mx, my - 15);
            color(g, 0xe4e6d9);
            g.setFont(new Font("Dialog", Font.PLAIN, 13));
            g.drawString("Green: restored     Gold: villagers     Red: enemies     White: you", mx, my + mh + 22);
        }
    }

    private void drawMap(Graphics2D g, int x, int y, int w, int h) {
        rect(g, 0x252b23, x - 3, y - 3, w + 6, h + 6);
        rect(g, 0x605548, x, y, w, h);
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++)
                if (living[r][c]) rect(g, 0x71a759, x + c * w / COLS, y + r * h / ROWS,
                        Math.max(1, (c + 1) * w / COLS - c * w / COLS), Math.max(1, (r + 1) * h / ROWS - r * h / ROWS));
        int dotSize = 3;
        if (w > 200) {
            dotSize = 4;
        }
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            rect(g, 0xc65e4f, x + e.x * w / COLS - 1, y + e.y * h / ROWS - 1, dotSize, dotSize);
        }
        for (int i = 0; i < 3; i++) {
            int sx = x + villagerX[i] * w / COLS, sy = y + villagerY[i] * h / ROWS;
            rect(g, 0xf1c358, sx - 3, sy - 3, 6, 6);
            if (w > 200) {
                color(g, 0xffdc88);
                g.setFont(new Font("Dialog", Font.BOLD, 12));
                g.drawString(names[i], sx + 6, sy - 5);
            }
        }
        rect(g, 0xffffff, x + playerX * w / COLS - 2, y + playerY * h / ROWS - 2, 5, 5);
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.VK_W || k == KeyEvent.VK_UP) upPressed = true;
        if (k == KeyEvent.VK_S || k == KeyEvent.VK_DOWN) downPressed = true;
        if (k == KeyEvent.VK_A || k == KeyEvent.VK_LEFT) leftPressed = true;
        if (k == KeyEvent.VK_D || k == KeyEvent.VK_RIGHT) rightPressed = true;
        if (k == KeyEvent.VK_E) interact();
        if (k == KeyEvent.VK_T) trade();
        if (k == KeyEvent.VK_SPACE) shoot();
        if (k == KeyEvent.VK_Q) castLife();
        if (k == KeyEvent.VK_R) castBurst();
        if (k == KeyEvent.VK_M && !mapKeyPressed) {
            showMap = !showMap;
            mapKeyPressed = true;
        }
        repaint();
    }

    @Override
    public void keyReleased(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.VK_W || k == KeyEvent.VK_UP) upPressed = false;
        if (k == KeyEvent.VK_S || k == KeyEvent.VK_DOWN) downPressed = false;
        if (k == KeyEvent.VK_A || k == KeyEvent.VK_LEFT) leftPressed = false;
        if (k == KeyEvent.VK_D || k == KeyEvent.VK_RIGHT) rightPressed = false;
        if (k == KeyEvent.VK_M) mapKeyPressed = false;
    }

    @Override
    public void keyTyped(KeyEvent e) {
    }

    private static BufferedImage testImage(Image image) {
        BufferedImage result = new BufferedImage(image.getWidth(null), image.getHeight(null),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        return result;
    }

    private static void check(boolean result, String name) {
        if (!result) throw new IllegalStateException("Failed: " + name);
    }
    static void runTests() {
        GamePanel game = new GamePanel();
        check(game.enemies.size() >= 3, "enemies spawned");
        game.enemies.clear();
        check(game.restoredTiles == 1, "starting tile");
        for (int d = 0; d < 4; d++) {
            BufferedImage a = testImage(game.playerImages[d][1]);
            BufferedImage b = testImage(game.playerImages[d][2]);
            boolean changed = false;
            for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++)
                if (a.getRGB(x, y) != b.getRGB(x, y)) changed = true;
            check(changed, "different walking frames for direction " + d);
        }
        game.rightPressed = true;
        game.actionPerformed(null);
        game.rightPressed = false;
        check(game.moving && game.playerX == 51, "movement begins");
        game.actionPerformed(null);
        check(game.playerSprite() == game.playerImages[3][1], "right walking frame 1");
        game.actionPerformed(null);
        game.actionPerformed(null);
        check(game.playerSprite() == game.playerImages[3][2], "right walking frame 2");
        game.actionPerformed(null);
        check(game.living[40][51] && !game.moving, "movement restores tiles");
        game.downPressed = true;
        game.actionPerformed(null);
        game.downPressed = false;
        for (int i = 0; i < 4; i++) game.actionPerformed(null);
        check(game.gold == 1 && game.objects[41][51] == GamePanel.EMPTY, "coin pickup");
        game.playerX = 48;
        game.playerY = 39;
        game.facingX = 0;
        game.facingY = -1;
        game.interact();
        check(game.wood == 2, "dead tree harvesting");
        game.playerX = 51;
        game.playerY = 38;
        game.interact();
        check(game.stone == 2 && game.ore == 1, "ore mining");
        game.playerX = 48;
        game.playerY = 40;
        game.facingX = -1;
        game.facingY = 0;
        game.interact();
        check(game.gold == 9 && game.wood == 4, "chest loot");
        game.interact();
        check(game.gold == 9, "chest not repeatable");
        game.playerX = 55;
        game.playerY = 39;
        game.facingX = 0;
        game.facingY = -1;
        game.interact();
        check(game.wood == 7 && game.gold == 13, "house loot");
        game.playerX = 52;
        game.playerY = 40;
        game.facingX = 1;
        game.facingY = 0;
        game.interact();
        check(game.questStatus[0] == 1, "accept quest");
        game.interact();
        check(game.questStatus[0] == 2 && game.gold == 28 && game.wood == 2, "complete quest");
        game.trade();
        check(game.wood == 0 && game.gold == 32, "trade");
        game.setSize(1000, 680);
        BufferedImage image = new BufferedImage(1000, 680, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        game.paint(g);
        game.showMap = true;
        game.paint(g);
        g.dispose();
        System.out.println("PASS: asset loading, animated walking, restoration, coins, harvesting, chest, house, quest, trade, map and rendering.");
        testCombat();
    }


    private static void testCombat() {
        GamePanel g = new GamePanel();
        g.enemies.clear();
        g.playerX = 40;
        g.playerY = 40;
        g.facingX = 1;
        g.facingY = 0;
        for (int y = 35; y < 46; y++) for (int x = 35; x < 47; x++) {
            g.objects[y][x] = GamePanel.EMPTY;
        }
        g.objects[40][42] = GamePanel.TREE;
        g.restore(42, 40);
        int restoredBefore = g.restoredTiles;
        g.damageLand(42, 40, 1);
        check(!g.living[40][42] && g.objects[40][42] == GamePanel.DEAD_TREE &&
                g.corruption[40][42] == 1 && g.restoredTiles == restoredBefore - 1, "fire damages trees");
        g.damageLand(41, 41, 2);
        g.damageLand(40, 41, 3);
        check(g.corruption[41][41] == 2 && g.corruption[41][40] == 3, "toxin and smoke");
        g.castLife();
        check(g.living[40][42] && g.objects[40][42] == GamePanel.TREE
                && g.corruption[41][41] == 0 && g.corruption[41][40] == 0, "life bloom cleanses and regrows");
        int count = g.restoredTiles;
        g.castLife();
        check(g.restoredTiles == count && g.effects.size() == 1, "life cooldown");

        g.objects[40][42] = GamePanel.EMPTY;
        Enemy wolf = new Enemy(Enemy.FIRE_WOLF, 42, 40);
        g.enemies.add(wolf);
        g.shoot();
        g.shoot();
        check(g.bolts.size() == 1, "bolt cooldown");
        for (int i = 0; i < 5; i++) g.updateCombat();
        check(wolf.health == 2 && g.bolts.isEmpty(), "projectile damages enemy");
        Enemy slug = new Enemy(Enemy.TOXIN_SLUG, 40, 42);
        Enemy vulture = new Enemy(Enemy.SMOKY_VULTURE, 39, 40);
        g.enemies.add(slug);
        g.enemies.add(vulture);
        int goldBefore = g.gold;
        g.castBurst();
        check(g.enemies.isEmpty() && g.defeated == 3 && g.gold == goldBefore + 9, "burst defeats enemies and rewards gold");
        check(g.burstCooldown > 0, "burst cooldown");

        g.enemies.add(new Enemy(Enemy.TOXIN_SLUG, 43, 40));
        g.enemies.add(new Enemy(Enemy.SMOKY_VULTURE, 40, 43));
        g.combatTick = 74;
        g.updateCombat();
        boolean poison = false, smoke = false;
        for (int y = 36; y < 45; y++) for (int x = 36; x < 45; x++) {
            if (g.corruption[y][x] == 2) poison = true;
            if (g.corruption[y][x] == 3) smoke = true;
        }
        check(poison && smoke, "enemy AI damages tiles");
        g.harmPlayer(15, "Fire wolf");
        check(g.playerHealth == 85, "player damage");
        g.harmPlayer(15, "Fire wolf");
        check(g.playerHealth == 85, "invincibility");
        g.invincible = 0;
        g.playerHealth = 1;
        g.harmPlayer(15, "Fire wolf");
        check(g.playerHealth == 100 && g.playerX == 50 && g.playerY == 40 && g.gold == goldBefore + 9, "safe respawn preserves inventory");
        g.damageLand(50, 40, 1);
        check(g.living[40][50], "protected spawn");
        g.setSize(1000, 680);
        g.showMap = false;
        g.playerX = 40;
        g.playerY = 40;
        g.boltCooldown = 0;
        g.lifeCooldown = 0;
        g.shoot();
        g.castLife();
        BufferedImage image = new BufferedImage(1000, 680, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        g.paint(graphics);
        g.showMap = true;
        g.paint(graphics);
        graphics.dispose();
        g.bolts.clear();
        g.boltCooldown = 0;
        g.shoot();
        check(g.bolts.isEmpty(), "map pauses casting");
        g.showMap = false;
        g.enemies.clear();
        g.playerX = 40;
        g.playerY = 40;
        g.enemies.add(new Enemy(Enemy.FIRE_WOLF, 41, 40));
        g.rightPressed = true;
        g.actionPerformed(null);
        g.rightPressed = false;
        check(g.playerX == 40 && !g.moving, "player cannot walk through enemies");
        g.enemies.clear();
        g.playerX = 0;
        g.playerY = 0;
        g.lifeCooldown = 0;
        g.castLife();
        check(g.living[0][0], "area spells are safe at world borders");
        System.out.println("PASS: enemy spawn, all environmental damage, two area spells, projectiles, cooldowns, enemy reward, HP, respawn, map pause, collision and rendering.");
    }

}
