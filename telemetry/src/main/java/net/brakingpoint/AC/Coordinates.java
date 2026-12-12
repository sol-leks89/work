package net.brakingpoint.AC;

/** A 3-component float vector (x, y, z), 12 bytes in AC's shared memory. */
public class Coordinates {

    public static final int SIZE = 12;

    private float x;
    private float y;
    private float z;

    public Coordinates() { }

    public Coordinates(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public float getX() { return x; }
    public void setX(float x) { this.x = x; }
    public float getY() { return y; }
    public void setY(float y) { this.y = y; }
    public float getZ() { return z; }
    public void setZ(float z) { this.z = z; }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ", " + z + ")";
    }
}
