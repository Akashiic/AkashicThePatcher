package com.gildedgames.the_aether.player;

import cpw.mods.fml.relauncher.ReflectionHelper;

public class PlayerAether {
    public static class Base {
        private boolean jumping;
    }

    public static class Player extends Base {
        public Player(boolean value) {
            super.jumping = value;
        }
    }

    public boolean onUpdate(Player player) {
        return ReflectionHelper.<Boolean, Base>getPrivateValue(Base.class, player, "jumping", "field_70703_bu");
    }
}
