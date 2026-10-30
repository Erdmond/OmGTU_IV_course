package test;

public class Cat extends Entity implements IAnimal { // class
    public void meow() {
        System.out.println(this.name + ": Meow!");
    };

    public void live() {
        System.out.println(this.name + " live her/his life.");
    }
}
