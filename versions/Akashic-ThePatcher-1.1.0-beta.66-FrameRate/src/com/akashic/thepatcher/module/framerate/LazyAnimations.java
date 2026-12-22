package com.akashic.thepatcher.module.framerate;

import java.util.ArrayList;
import java.util.List;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizons.angelica.mixins.interfaces.IPatchedTextureAtlasSprite;
import com.gtnewhorizons.angelica.proxy.ClientProxy;

/**
 * Animated sprites of one texture atlas. With Angelica's "animate only visible textures", hidden sprites upload nothing,
 * but the atlas still walks all of them (thousands in this pack) every tick to advance their frame counters. Here only
 * the sprites marked as seen since the last tick are visited; the others catch up, in one step, when they are seen again.
 */
public final class LazyAnimations {

    public static final String DISABLE = "akashic.lazyTextureAnimation.disable";
    public static boolean enabled = !Boolean.getBoolean(DISABLE);

    private static boolean failed;
    private static boolean announced;

    private final Object lock = new Object();
    private ArrayList<LazySprite> marked = new ArrayList<LazySprite>();
    private ArrayList<LazySprite> working = new ArrayList<LazySprite>();
    /** Sprites that are also in another atlas: visited every tick, as before. */
    private final ArrayList<LazySprite> shared = new ArrayList<LazySprite>();
    private int tick;
    private boolean dirty = true;
    private int size = -1;
    private Object first;
    private Object last;

    /** The atlas was stitched again. */
    public void invalidate() {
        dirty = true;
    }

    /** Called for each mark of a sprite this atlas owns, by any thread. */
    public void mark(LazySprite sprite) {
        synchronized (lock) {
            if (sprite.akashic$isQueued()) return;
            sprite.akashic$setQueued(true);
            marked.add(sprite);
        }
    }

    /**
     * One tick of the atlas, whose texture is bound.
     *
     * @return true when the sprites were handled here; false when the original loop has to run
     */
    public boolean update(List<?> sprites) {
        if (failed) return false;
        if (!enabled || !ClientProxy.options().performance.animateOnlyVisibleTextures) {
            dirty = true;
            return false;
        }
        try {
            if (dirty || changed(sprites)) {
                adopt(sprites);
                return false;
            }
            tick++;
            synchronized (lock) {
                final ArrayList<LazySprite> swap = working;
                working = marked;
                marked = swap;
                for (int i = 0; i < working.size(); i++) working.get(i).akashic$setQueued(false);
            }
            for (int i = 0; i < working.size(); i++) {
                final LazySprite sprite = working.get(i);
                if (sprite.akashic$owner() != this) continue;
                sprite.akashic$catchUp(tick);
                ((IPatchedTextureAtlasSprite) sprite).angelica$tickAnimation(true);
            }
            working.clear();
            for (int i = 0; i < shared.size(); i++) {
                ((IPatchedTextureAtlasSprite) shared.get(i)).angelica$tickAnimation(true);
            }
            return true;
        } catch (RuntimeException e) {
            fail(e.toString());
            return false;
        } catch (LinkageError e) {
            fail(e.toString());
            return false;
        }
    }

    private boolean changed(List<?> sprites) {
        final int now = sprites.size();
        return now != size || now > 0 && (sprites.get(0) != first || sprites.get(now - 1) != last);
    }

    /** The original loop runs in this same tick, so every sprite is up to date at the current tick. */
    private void adopt(List<?> sprites) {
        synchronized (lock) {
            marked.clear();
        }
        shared.clear();
        size = sprites.size();
        for (int i = 0; i < size; i++) {
            final LazySprite sprite = (LazySprite) sprites.get(i);
            final LazyAnimations owner = sprite.akashic$owner();
            if (owner != null && owner != this) {
                shared.add(sprite);
            } else {
                sprite.akashic$adopt(this, tick);
            }
        }
        first = size > 0 ? sprites.get(0) : null;
        last = size > 0 ? sprites.get(size - 1) : null;
        // Without working marks nothing would ever move: check one before trusting them.
        for (int i = 0; i < size; i++) {
            final LazySprite sprite = (LazySprite) sprites.get(i);
            if (sprite.akashic$owner() != this) continue;
            ((IPatchedTextureAtlasSprite) sprite).angelica$markNeedsAnimationUpdate();
            if (!sprite.akashic$isQueued()) {
                fail("Angelica's visibility mark was not found");
                return;
            }
            break;
        }
        dirty = false;
        if (!announced && size > 0) {
            announced = true;
            BundleLog.info("Texture animation: hidden sprites catch up when seen (" + size + " animated sprites in the first atlas).");
        }
    }

    private static void fail(String reason) {
        failed = true;
        BundleLog.warn("Texture animation left as Angelica does it: " + reason + ".");
    }
}
