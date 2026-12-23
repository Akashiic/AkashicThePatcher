package dev.rndmorris.salisarcana.notifications;

/** The order of Salis Arcana 1.1.67. */
public class Updater {

    public volatile Thread asked;
    public volatile Object told;
    private boolean hasCheckedVersion;

    public void onLogin(Object event) {
        if (!this.hasCheckedVersion) {
            this.hasCheckedVersion = true;
            asked = Thread.currentThread();
            told = event;
        }
    }
}
