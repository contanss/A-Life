public class Bolt {
    public double x;
    public double y;
    public double remaining = 6;
    public int dx;
    public int dy;

    public Bolt(double x, double y, int dx, int dy) {
        this.x = x;
        this.y = y;
        this.dx = dx;
        this.dy = dy;
    }
}
