package com.mukminov;

import com.mukminov.api.generated.dto.RoadmapStepDto;
import com.mukminov.api.generated.dto.RoadmapStepStatusUpdateDto;
import com.mukminov.entity.RoadmapStep;
import com.mukminov.mapper.RoadmapStepMapper;
import com.mukminov.repository.RoadmapRepository;
import com.mukminov.repository.RoadmapStepRepository;
import com.mukminov.service.core.impl.RoadmapStepServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoadmapStepServiceImplTest {

    @Mock private RoadmapStepRepository stepRepository;
    @Mock private RoadmapRepository roadmapRepository;
    @Mock private RoadmapStepMapper stepMapper;

    @InjectMocks
    private RoadmapStepServiceImpl roadmapStepService;

    @Test
    void changeStepStatus_ShouldSetStartedAt_WhenTransitioningToInProgress() {
        // Arrange
        RoadmapStep step = RoadmapStep.builder()
                .stepOrder(2)
                .title("Step 2")
                .status(RoadmapStep.StepStatus.LOCKED)
                .startedAt(null)
                .build();
        step.setId(10L);

        RoadmapStepStatusUpdateDto statusDto = new RoadmapStepStatusUpdateDto();
        statusDto.setStatus("IN_PROGRESS");

        when(stepRepository.findById(10L)).thenReturn(Optional.of(step));
        when(stepRepository.save(any(RoadmapStep.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stepMapper.toDto(any(RoadmapStep.class))).thenReturn(new RoadmapStepDto());

        // Act
        roadmapStepService.changeStepStatus(10L, statusDto);

        // Assert
        assertEquals(RoadmapStep.StepStatus.IN_PROGRESS, step.getStatus());
        assertNotNull(step.getStartedAt());
        verify(stepRepository).save(step);
    }

    @Test
    void changeStepStatus_ShouldPreserveStartedAt_WhenAlreadyInProgress() {
        // Arrange
        LocalDateTime originalStartedAt = LocalDateTime.of(2026, 1, 10, 12, 0);
        RoadmapStep step = RoadmapStep.builder()
                .stepOrder(1)
                .title("Step 1")
                .status(RoadmapStep.StepStatus.IN_PROGRESS)
                .startedAt(originalStartedAt)
                .build();
        step.setId(11L);

        RoadmapStepStatusUpdateDto statusDto = new RoadmapStepStatusUpdateDto();
        statusDto.setStatus("IN_PROGRESS");

        when(stepRepository.findById(11L)).thenReturn(Optional.of(step));
        when(stepRepository.save(any(RoadmapStep.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stepMapper.toDto(any(RoadmapStep.class))).thenReturn(new RoadmapStepDto());

        // Act
        roadmapStepService.changeStepStatus(11L, statusDto);

        // Assert
        assertEquals(originalStartedAt, step.getStartedAt());
    }
}
