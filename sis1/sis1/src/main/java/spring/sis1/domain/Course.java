package spring.sis1.domain;

public class Course {
    private final long id;
    private final String code;
    private final String title;
    private final int credits;
    private final int capacity;

    public Course(long id, String code, String title, int credits, int capacity) {
        this.id = id;
        this.code = code;
        this.title = title;
        this.credits = credits;
        this.capacity = capacity;
    }

    public long getId() { return id; }
    public String getCode() { return code; }
    public String getTitle() { return title; }
    public int getCredits() { return credits; }
    public int getCapacity() { return capacity; }
}
