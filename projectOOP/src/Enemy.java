import java.awt.Image;

public class Enemy {
    public static final int FIRE_WOLF = 0;
    public static final int TOXIN_SLUG = 1;
    public static final int SMOKY_VULTURE = 2;

    public int type;
    public int x;
    public int y;
    public int health;
    public int maxHealth;
    public int damage;
    public int moveDelay;
    public int goldReward;
    public String name;
    public int facing = 1;
    public int hitFlash = 0;

    private Image firstImage;
    private Image secondImage;

    public Enemy(int type, int x, int y) {
        this.type = type;
        this.x = x;
        this.y = y;

        String imageName;
        if (type == FIRE_WOLF) {
            name = "Fire wolf";
            maxHealth = 4;
            damage = 15;
            moveDelay = 16;
            imageName = "fire_wolf";
            goldReward = 4;
        } else if (type == TOXIN_SLUG) {
            name = "Toxin slug";
            maxHealth = 3;
            damage = 9;
            moveDelay = 25;
            imageName = "toxin_slug";
            goldReward = 2;
        } else if (type == SMOKY_VULTURE) {
            name = "Smoky vulture";
            maxHealth = 3;
            damage = 12;
            moveDelay = 15;
            imageName = "smoky_vulture";
            goldReward = 3;
        } else {
            throw new IllegalArgumentException("Unknown enemy type: " + type);
        }
        health = maxHealth;
        firstImage = GamePanel.loadImage("enemies/" + imageName + "_1");
        secondImage = GamePanel.loadImage("enemies/" + imageName + "_2");
    }

    public Image currentImage(int combatTick) {
        if ((combatTick / 5) % 2 == 0) {
            return firstImage;
        }
        return secondImage;
    }
}
