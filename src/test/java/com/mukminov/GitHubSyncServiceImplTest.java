package com.mukminov;

import com.mukminov.client.GitHubClient;
import com.mukminov.entity.Consultation;
import com.mukminov.entity.Roadmap;
import com.mukminov.entity.RoadmapStep;
import com.mukminov.entity.User;
import com.mukminov.mapper.RoadmapStepMapper;
import com.mukminov.metrics.MentorFlowMetrics;
import com.mukminov.repository.ConsultationRepository;
import com.mukminov.repository.RoadmapStepRepository;
import com.mukminov.service.integration.impl.GitHubSyncServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GitHubSyncServiceImplTest {

    @Mock private RoadmapStepRepository stepRepository;
    @Mock private ConsultationRepository consultationRepository;
    @Mock private RoadmapStepMapper stepMapper;
    @Mock private GitHubClient gitHubClient;
    @Mock private MentorFlowMetrics metrics;

    @InjectMocks
    private GitHubSyncServiceImpl gitHubSyncService;

    private RoadmapStep buildActiveStep(Long stepId, Integer requiredCommits, LocalDateTime startedAt) {
        User mentor = User.builder().username("mentor1").password("p").email("m@test.ru").build();
        mentor.setId(1L);
        User mentee = User.builder().username("mentee1").password("p").email("u@test.ru").githubUsername("octocat").build();
        mentee.setId(2L);

        Roadmap roadmap = Roadmap.builder()
                .title("Java Path")
                .mentor(mentor)
                .mentee(mentee)
                .maxAfkDays(5)
                .meetLink("https://meet.example.com/room")
                .build();

        RoadmapStep step = RoadmapStep.builder()
                .stepOrder(1)
                .title("Implement Sync")
                .contentLink("https://github.com/octocat/demo-repo")
                .requiredCommits(requiredCommits)
                .status(RoadmapStep.StepStatus.IN_PROGRESS)
                .roadmap(roadmap)
                .startedAt(startedAt)
                .build();
        step.setId(stepId);
        step.setActualCommits(2);
        return step;
    }

    @Test
    void syncActiveSteps_ShouldMoveStepToReview_WhenRequiredCommitsReached() {
        // Arrange
        RoadmapStep step = buildActiveStep(1L, 5, LocalDateTime.now().minusDays(1));
        when(stepRepository.findAllByStatusWithMentee(RoadmapStep.StepStatus.IN_PROGRESS))
                .thenReturn(List.of(step));
        when(gitHubClient.getCommitsCount(eq("octocat"), eq("demo-repo"), eq("octocat"), anyString()))
                .thenReturn(5);

        // Act
        gitHubSyncService.syncActiveSteps();

        // Assert
        assertEquals(5, step.getActualCommits());
        assertEquals(RoadmapStep.StepStatus.REVIEW, step.getStatus());
        verify(stepRepository).save(step);
        verify(consultationRepository, never()).save(any());
        verify(metrics).recordGitHubSyncDuration(anyLong());
    }

    @Test
    void syncActiveSteps_ShouldPreserveActualCommits_WhenGitHubApiFails() {
        // Arrange
        RoadmapStep step = buildActiveStep(2L, 5, LocalDateTime.now().minusDays(10));
        when(stepRepository.findAllByStatusWithMentee(RoadmapStep.StepStatus.IN_PROGRESS))
                .thenReturn(List.of(step));
        when(gitHubClient.getCommitsCount(eq("octocat"), eq("demo-repo"), eq("octocat"), anyString()))
                .thenReturn(null);

        // Act
        gitHubSyncService.syncActiveSteps();

        // Assert
        assertEquals(2, step.getActualCommits());
        assertEquals(RoadmapStep.StepStatus.IN_PROGRESS, step.getStatus());
        verify(stepRepository, never()).save(any());
        verify(consultationRepository, never()).save(any());
    }

    @Test
    void syncActiveSteps_ShouldHandleNullRequiredCommitsWithoutNpe() {
        // Arrange
        RoadmapStep step = buildActiveStep(3L, null, LocalDateTime.now().minusDays(1));
        when(stepRepository.findAllByStatusWithMentee(RoadmapStep.StepStatus.IN_PROGRESS))
                .thenReturn(List.of(step));
        when(gitHubClient.getCommitsCount(eq("octocat"), eq("demo-repo"), eq("octocat"), anyString()))
                .thenReturn(4);

        // Act
        assertDoesNotThrow(() -> gitHubSyncService.syncActiveSteps());

        // Assert
        assertEquals(4, step.getActualCommits());
        assertEquals(RoadmapStep.StepStatus.IN_PROGRESS, step.getStatus());
        verify(stepRepository).save(step);
    }

    @Test
    void syncActiveSteps_ShouldContinueBatch_WhenOneStepThrowsException() {
        // Arrange
        RoadmapStep brokenStep = buildActiveStep(4L, 5, LocalDateTime.now().minusDays(1));
        RoadmapStep validStep = buildActiveStep(5L, 3, LocalDateTime.now().minusDays(1));
        when(stepRepository.findAllByStatusWithMentee(RoadmapStep.StepStatus.IN_PROGRESS))
                .thenReturn(List.of(brokenStep, validStep));
        when(gitHubClient.getCommitsCount(eq("octocat"), eq("demo-repo"), eq("octocat"), anyString()))
                .thenThrow(new RuntimeException("Transient failure"))
                .thenReturn(3);

        // Act
        gitHubSyncService.syncActiveSteps();

        // Assert
        assertEquals(RoadmapStep.StepStatus.REVIEW, validStep.getStatus());
        verify(stepRepository, times(1)).save(validStep);
    }

    @Test
    void syncActiveSteps_ShouldScheduleConsultation_WhenMenteeIsAfk() {
        // Arrange
        RoadmapStep step = buildActiveStep(6L, 5, LocalDateTime.now().minusDays(7));
        when(stepRepository.findAllByStatusWithMentee(RoadmapStep.StepStatus.IN_PROGRESS))
                .thenReturn(List.of(step));
        when(gitHubClient.getCommitsCount(eq("octocat"), eq("demo-repo"), eq("octocat"), anyString()))
                .thenReturn(1);
        when(consultationRepository.existsByMenteeIdAndStatus(2L, Consultation.ConsultationStatus.SCHEDULED))
                .thenReturn(false);

        // Act
        gitHubSyncService.syncActiveSteps();

        // Assert
        assertEquals(1, step.getActualCommits());
        verify(consultationRepository).save(any(Consultation.class));
        verify(stepRepository).save(step);
    }
}
