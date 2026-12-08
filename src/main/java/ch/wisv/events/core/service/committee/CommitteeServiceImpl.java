package ch.wisv.events.core.service.committee;

import ch.wisv.events.core.exception.normal.CommitteeInvalidException;
import ch.wisv.events.core.model.committee.Committee;
import ch.wisv.events.core.repository.CommitteeRepository;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CommitteeService implementation.
 *
 * <p>There are only a few dozen committees and they are read on almost every admin page, so they are kept in memory
 * and reloaded after a change, or after {@link #CACHE_MILLIS} in case another instance changed them.
 */
@Service("committees")
public class CommitteeServiceImpl implements CommitteeService {

    /** How long the in-memory copy is used before it is read again. */
    private static final long CACHE_MILLIS = 60_000;

    /** Group names as Google Groups allows them: letters, digits, dots, dashes and underscores. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,63}");

    /** Longest display name. */
    private static final int MAX_DISPLAY_NAME = 100;

    /** CommitteeRepository. */
    private final CommitteeRepository committeeRepository;

    /** Committees by name, ordered by display name. */
    private volatile Map<String, Committee> cache;

    /** When {@link #cache} was loaded. */
    private volatile long cacheLoadedAt;

    /**
     * CommitteeServiceImpl constructor.
     *
     * @param committeeRepository of type CommitteeRepository
     */
    public CommitteeServiceImpl(CommitteeRepository committeeRepository) {
        this.committeeRepository = committeeRepository;
    }

    private Map<String, Committee> committees() {
        Map<String, Committee> current = cache;
        if (current == null || System.currentTimeMillis() - cacheLoadedAt > CACHE_MILLIS) {
            Map<String, Committee> loaded = new LinkedHashMap<>();
            committeeRepository.findAllByOrderByDisplayNameAsc().forEach(c -> loaded.put(c.getName(), c));
            current = Collections.unmodifiableMap(loaded);
            cache = current;
            cacheLoadedAt = System.currentTimeMillis();
        }
        return current;
    }

    private void invalidate() {
        cache = null;
    }

    private static String normalize(String name) {
        return name == null ? null : name.trim().toUpperCase(Locale.ROOT);
    }

    @Override
    public List<Committee> getAll() {
        return List.copyOf(committees().values());
    }

    @Override
    public List<Committee> getSelectable(String current) {
        return committees().values().stream()
                .filter(c -> c.isActive() || c.getName().equals(current))
                .toList();
    }

    @Override
    public Optional<Committee> get(String name) {
        return Optional.ofNullable(name == null ? null : committees().get(normalize(name)));
    }

    @Override
    public boolean exists(String name) {
        return this.get(name).isPresent();
    }

    @Override
    public String displayName(String name) {
        if (name == null) {
            return "";
        }
        return this.get(name).map(Committee::getDisplayName).orElse(name);
    }

    @Override
    public List<String> namesMatching(String word) {
        return committees().values().stream()
                .filter(c -> c.getName().toLowerCase(Locale.ROOT).contains(word)
                        || c.getDisplayName().toLowerCase(Locale.ROOT).contains(word))
                .map(Committee::getName)
                .toList();
    }

    @Override
    public List<String> fromGroups(Collection<String> groups) {
        Map<String, Committee> all = committees();
        return groups.stream()
                .filter(Objects::nonNull)
                .map(CommitteeServiceImpl::normalize)
                .filter(all::containsKey)
                .distinct()
                .toList();
    }

    @Override
    @Transactional
    public Committee create(String name, String displayName) throws CommitteeInvalidException {
        if (name == null || !NAME.matcher(name.trim()).matches()) {
            throw new CommitteeInvalidException("The group name must be the committee's group name as used in the CH "
                    + "login: 1 to 64 letters, digits, dots, dashes or underscores.");
        }
        String normalized = normalize(name);
        if (committeeRepository.existsById(normalized)) {
            throw new CommitteeInvalidException("A committee with group name " + normalized + " already exists.");
        }
        Committee committee = committeeRepository.save(new Committee(normalized, validDisplayName(displayName)));
        this.invalidate();

        return committee;
    }

    @Override
    @Transactional
    public Committee update(String name, String displayName, boolean active) throws CommitteeInvalidException {
        Committee committee = committeeRepository.findById(Objects.requireNonNullElse(normalize(name), ""))
                .orElseThrow(() -> new CommitteeInvalidException("Committee " + name + " does not exist."));
        committee.setDisplayName(validDisplayName(displayName));
        committee.setActive(active);
        committee = committeeRepository.save(committee);
        this.invalidate();

        return committee;
    }

    @Override
    @Transactional
    public void delete(String name) throws CommitteeInvalidException {
        Committee committee = committeeRepository.findById(Objects.requireNonNullElse(normalize(name), ""))
                .orElseThrow(() -> new CommitteeInvalidException("Committee " + name + " does not exist."));
        long events = committeeRepository.countEvents(committee.getName());
        long webhooks = committeeRepository.countWebhooks(committee.getName());
        if (events > 0 || webhooks > 0) {
            throw new CommitteeInvalidException(committee.getDisplayName() + " still organizes " + events
                    + " event(s) and has " + webhooks + " webhook(s). Make it inactive instead, so it is no "
                    + "longer offered for new events.");
        }
        committeeRepository.deleteMemberships(committee.getName());
        committeeRepository.delete(committee);
        this.invalidate();
    }

    @Override
    public Map<String, Long> countEventsPerCommittee() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Object[] row : committeeRepository.countEventsPerCommittee()) {
            counts.put((String) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static String validDisplayName(String displayName) throws CommitteeInvalidException {
        String trimmed = displayName == null ? "" : displayName.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_DISPLAY_NAME) {
            throw new CommitteeInvalidException("The display name is required and at most " + MAX_DISPLAY_NAME
                    + " characters.");
        }
        return trimmed;
    }
}
