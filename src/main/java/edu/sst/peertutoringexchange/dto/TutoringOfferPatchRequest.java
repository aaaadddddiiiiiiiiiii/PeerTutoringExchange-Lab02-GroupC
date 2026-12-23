package edu.sst.peertutoringexchange.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * PATCH body: only supplied fields change. A missing field and an explicit null
 * both mean "leave unchanged", because every field is required on the record.
 */
public record TutoringOfferPatchRequest(
        @Pattern(regexp = "(?s).*\\S.*", message = "must not be blank") @Size(max = 150) String title,
        @Pattern(regexp = "(?s).*\\S.*", message = "must not be blank") @Size(max = 2000) String description,
        @Size(min = 1, message = "must not be empty") List<@NotBlank @Size(max = 50) String> tags,
        Long ownerId) {
}
