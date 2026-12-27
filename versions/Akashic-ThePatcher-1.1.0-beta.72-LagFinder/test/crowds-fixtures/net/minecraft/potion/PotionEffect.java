package net.minecraft.potion;

public class PotionEffect {
    public final int id;
    public int duration;
    private int amplifier;
    private boolean ambient;

    public PotionEffect(int id, int duration, int amplifier, boolean ambient) {
        this.id = id;
        this.duration = duration;
        this.amplifier = amplifier;
        this.ambient = ambient;
    }

    public int func_76459_b() {
        return duration;
    }

    public void func_76452_a(PotionEffect other) {
        if (other.amplifier > amplifier) {
            amplifier = other.amplifier;
            duration = other.duration;
        } else if (other.amplifier == amplifier && duration < other.duration) {
            duration = other.duration;
        } else if (!other.ambient && ambient) {
            ambient = other.ambient;
        }
    }

    @Override
    public String toString() {
        return id + "x" + amplifier + (ambient ? "a" : "");
    }
}
