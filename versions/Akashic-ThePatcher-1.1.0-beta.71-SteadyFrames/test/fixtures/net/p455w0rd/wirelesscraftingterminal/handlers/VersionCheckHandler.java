package net.p455w0rd.wirelesscraftingterminal.handlers;

/** The order of Wireless Crafting Terminal 1.13.0, with a web site that takes its time. */
public class VersionCheckHandler {

    public Thread asked;
    public int asks;
    public String told;
    public boolean done;

    public void tick() {
        if (!done) this.checkVersion("player");
    }

    private void checkVersion(String player) {
        if (!this.fetchVersion().equals("1.13.0")) {
            told = player;
        }
        done = true;
    }

    private String fetchVersion() {
        asked = Thread.currentThread();
        asks++;
        try {
            Thread.sleep(300);
        } catch (InterruptedException stop) {
            return "1.13.0";
        }
        return "1.14.0";
    }
}
