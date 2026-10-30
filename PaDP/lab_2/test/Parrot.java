package test;

public class Parrot extends Entity implements IAnimal, IFlyable {
    /* This class is simple class */
    public void live() {
        System.out.println(this.name + " live her/his life.");
    }

    public void fly() {
        System.out.println(this.name + " flying in the sky.");
    }
}
