package com.akashic.thepatcher.module.framerate;

/** What {@link LazyAnimations} keeps on each TextureAtlasSprite (added by MixinTextureAtlasSpriteLazy). */
public interface LazySprite {

    LazyAnimations akashic$owner();

    /** Takes the sprite as up to date at {@code tick}, with no pending mark. */
    void akashic$adopt(LazyAnimations owner, int tick);

    boolean akashic$isQueued();

    void akashic$setQueued(boolean queued);

    /** Advances the frame counters by the ticks that went by unseen, so that the sprite is at {@code tick}. */
    void akashic$catchUp(int tick);
}
