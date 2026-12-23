package edu.sst.peertutoringexchange.service;

import edu.sst.peertutoringexchange.dto.TutorProfileCreateRequest;
import edu.sst.peertutoringexchange.dto.TutorProfilePatchRequest;
import edu.sst.peertutoringexchange.dto.TutorProfileReplaceRequest;
import edu.sst.peertutoringexchange.dto.TutorProfileResponse;
import edu.sst.peertutoringexchange.entity.TutorProfile;
import edu.sst.peertutoringexchange.repository.TutorProfileRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class TutorProfileService {

    private final TutorProfileRepository repository;

    public TutorProfileService(TutorProfileRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public TutorProfileResponse create(TutorProfileCreateRequest request) {
        checkEmailIsFree(request.email(), null);
        TutorProfile profile = new TutorProfile();
        profile.setName(request.name().trim());
        profile.setEmail(normalizeEmail(request.email()));
        profile.setBio(request.bio().trim());
        profile.setTags(Tags.normalize(request.tags()));
        return save(profile);
    }

    public List<TutorProfileResponse> findAll() {
        return repository.findAll(Sort.by("id")).stream().map(this::toResponse).toList();
    }

    public TutorProfileResponse findById(Long id) {
        return toResponse(getProfile(id));
    }

    @Transactional
    public TutorProfileResponse replace(Long id, TutorProfileReplaceRequest request) {
        TutorProfile profile = getProfile(id);
        checkEmailIsFree(request.email(), id);
        profile.setName(request.name().trim());
        profile.setEmail(normalizeEmail(request.email()));
        profile.setBio(request.bio().trim());
        profile.setTags(Tags.normalize(request.tags()));
        return save(profile);
    }

    @Transactional
    public TutorProfileResponse patch(Long id, TutorProfilePatchRequest request) {
        TutorProfile profile = getProfile(id);
        if (request.email() != null) {
            checkEmailIsFree(request.email(), id);
            profile.setEmail(normalizeEmail(request.email()));
        }
        if (request.name() != null) {
            profile.setName(request.name().trim());
        }
        if (request.bio() != null) {
            profile.setBio(request.bio().trim());
        }
        if (request.tags() != null) {
            profile.setTags(Tags.normalize(request.tags()));
        }
        return save(profile);
    }

    public List<TutorProfileResponse> searchByTag(String tag) {
        return repository.findDistinctByTag(Tags.searchTerm(tag)).stream().map(this::toResponse).toList();
    }

    private TutorProfile getProfile(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Tutor profile " + id + " not found"));
    }

    /** A profile may keep its own email, so its id is excluded on updates. */
    private void checkEmailIsFree(String email, Long currentId) {
        repository.findByEmailIgnoreCase(email).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw emailConflict();
            }
        });
    }

    /** Flushes now so the unique constraint also turns two simultaneous requests into a 409. */
    private TutorProfileResponse save(TutorProfile profile) {
        try {
            return toResponse(repository.saveAndFlush(profile));
        } catch (DataIntegrityViolationException e) {
            throw emailConflict();
        }
    }

    private ResponseStatusException emailConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Contact email is already in use");
    }

    private String normalizeEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    private TutorProfileResponse toResponse(TutorProfile profile) {
        return new TutorProfileResponse(profile.getId(), profile.getName(), profile.getEmail(),
                profile.getBio(), profile.getTags().stream().sorted().toList());
    }
}
