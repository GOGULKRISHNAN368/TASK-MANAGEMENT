package com.example.taskmanagement.task.repository;

import java.time.LocalDate;
import java.util.List;

import com.example.taskmanagement.task.entity.Task;
import com.example.taskmanagement.task.enums.TaskPriority;
import com.example.taskmanagement.task.enums.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<Task, Long> {

    boolean existsByUserId(Long userId);

    List<Task> findByUserId(Long userId);

    List<Task> findByStatus(TaskStatus status);

    List<Task> findByPriority(TaskPriority priority);

    List<Task> findByDueDate(LocalDate dueDate);

    List<Task> findByTitleContainingIgnoreCase(String title);

    @Query("""
            select t from Task t
            where (:status is null or t.status = :status)
              and (:userId is null or t.user.id = :userId)
              and (:priority is null or t.priority = :priority)
              and (:dueDate is null or t.dueDate = :dueDate)
              and (:search is null or lower(t.title) like lower(concat('%', :search, '%'))
                   or lower(coalesce(t.description, '')) like lower(concat('%', :search, '%')))
            order by t.createdAt desc
            """)
    List<Task> findWithFilters(@Param("status") TaskStatus status,
                               @Param("userId") Long userId,
                               @Param("priority") TaskPriority priority,
                               @Param("dueDate") LocalDate dueDate,
                               @Param("search") String search);
}
