package thaumcraft.api.aspects;

public class AspectList {
    public Aspect aspect;
    public int amount;

    public AspectList copy() {
        final AspectList copy = new AspectList();
        copy.aspect = aspect;
        copy.amount = amount;
        return copy;
    }

    public Aspect[] getAspects() {
        return new Aspect[] {aspect};
    }

    public int getAmount(Aspect aspect) {
        return amount;
    }
}
