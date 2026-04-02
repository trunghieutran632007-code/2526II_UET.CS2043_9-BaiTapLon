package uet.cs2043_9.group17;

public interface Subject {
    void addObverser(o: Observer);
    void removeObserver(o: Observer);
    void notifyObservers();
}
