package edu.sst.peertutoringexchange.service;

import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Tag rules shared by both services: tags are stored trimmed, in lower case, without duplicates. */
final class Tags {

    private Tags() {
    }

    static Set<String> normalize(Collection<String> tags) {
        Set<String> result = new HashSet<>();
        for (String tag : tags) {
            result.add(tag.trim().toLowerCase(Locale.ROOT));
        }
        return result;
    }

    static String searchTerm(String tag) {
        if (tag.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tag must not be blank");
        }
        return tag.trim();
    }
}
