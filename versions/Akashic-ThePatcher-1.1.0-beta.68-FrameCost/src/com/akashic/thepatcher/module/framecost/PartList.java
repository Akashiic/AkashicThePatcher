package com.akashic.thepatcher.module.framecost;

/** What a ModelRenderer remembers of the display list it compiled. The transformer adds it. */
public interface PartList {

    /** Scale of the boxes in the list; 0 before the first one. */
    float akashic$listScale();

    /** True the first time it is asked after a list was compiled. */
    boolean akashic$listRenewed();
}
