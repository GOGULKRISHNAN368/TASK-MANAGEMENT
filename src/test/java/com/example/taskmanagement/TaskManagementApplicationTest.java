package com.example.taskmanagement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

class TaskManagementApplicationTest {

    @Test
    void runsSpringApplication() {
        TaskManagementApplication app = new TaskManagementApplication();
        assertThat(app).isNotNull();

        try (MockedStatic<SpringApplication> springApplication = mockStatic(SpringApplication.class)) {
            ConfigurableApplicationContext context = mock(ConfigurableApplicationContext.class);
            String[] args = {"--server.port=0"};
            springApplication.when(() -> SpringApplication.run(TaskManagementApplication.class, args))
                    .thenReturn(context);

            TaskManagementApplication.main(args);

            springApplication.verify(() -> SpringApplication.run(TaskManagementApplication.class, args));
        }
    }
}
