package com.todoapp;

import java.io.Serializable;
import java.util.Date;
import java.util.UUID;

/**
 * Model for a single task.
 */
public class Task implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private String title;
    private String description;
    private boolean completed;
    private final Date createdAt;

    public Task(String title, String description) {
        this.id = UUID.randomUUID().toString();
        this.title = title == null ? "" : title;
        this.description = description == null ? "" : description;
        this.completed = false;
        this.createdAt = new Date();
    }

    // getters & setters
    public String getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title == null ? "" : title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description == null ? "" : description; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
    public Date getCreatedAt() { return createdAt; }

    @Override
    public String toString() {
        return title + (completed ? " [Done]" : "");
    }
}
