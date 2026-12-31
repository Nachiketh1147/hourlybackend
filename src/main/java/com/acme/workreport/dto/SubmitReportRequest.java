package com.acme.workreport.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubmitReportRequest(@NotNull Long periodId,
                                  @NotBlank(message = "Describe your work before submitting")
                                  @Size(max = 5000, message = "must be at most 5000 characters") String workDescription) {
}
