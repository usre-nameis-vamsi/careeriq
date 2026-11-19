package com.careeriq.job.service;

import com.careeriq.job.entity.JobSearchHistory;
import com.careeriq.job.repository.JobSearchHistoryRepository;
import com.careeriq.user.User;
import com.careeriq.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobSearchHistoryServiceTest {

    @Mock
    private JobSearchHistoryRepository historyRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private JobSearchHistoryService historyService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User("developer@careeriq.com", "Dev User", null, "hashed_pw", "USER");
        sampleUser.setId(42L);
    }

    @Test
    @DisplayName("recordSearch: persists valid search entry with correct user and query")
    void recordSearch_withValidParameters_savesEntryWithCorrectUserAndQuery() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(sampleUser));
        when(historyRepository.save(any(JobSearchHistory.class))).thenAnswer(inv -> inv.getArgument(0));

        JobSearchHistory result = historyService.recordSearch(
                42L,
                "Java Developer",
                "New York, NY",
                "REMOTE",
                "Mid-Senior",
                "remotive",
                15
        );

        assertThat(result).isNotNull();
        assertThat(result.getQuery()).isEqualTo("Java Developer");
        assertThat(result.getLocation()).isEqualTo("New York, NY");
        assertThat(result.getWorkArrangement()).isEqualTo("REMOTE");
        assertThat(result.getExperienceLevel()).isEqualTo("Mid-Senior");
        assertThat(result.getProviderUsed()).isEqualTo("remotive");
        assertThat(result.getResultsCount()).isEqualTo(15);
        assertThat(result.getUser()).isEqualTo(sampleUser);

        ArgumentCaptor<JobSearchHistory> captor = ArgumentCaptor.forClass(JobSearchHistory.class);
        verify(historyRepository, times(1)).save(captor.capture());
        assertThat(captor.getValue().getQuery()).isEqualTo("Java Developer");
    }

    @Test
    @DisplayName("recordSearch: accepts User entity overload and delegates correctly")
    void recordSearch_withUserEntityOverload_persistsSuccessfully() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(sampleUser));
        when(historyRepository.save(any(JobSearchHistory.class))).thenAnswer(inv -> inv.getArgument(0));

        JobSearchHistory result = historyService.recordSearch(
                sampleUser,
                "Spring Boot Engineer",
                null,
                "HYBRID",
                "Senior",
                "all",
                8
        );

        assertThat(result).isNotNull();
        assertThat(result.getQuery()).isEqualTo("Spring Boot Engineer");
        verify(historyRepository).save(any(JobSearchHistory.class));
    }

    @Test
    @DisplayName("recordSearch: null user or blank query returns null without database write")
    void recordSearch_whenQueryIsBlankOrUserNull_returnsNullWithoutPersisting() {
        JobSearchHistory nullUser = historyService.recordSearch((Long) null, "Java", null, null, null, null, 0);
        assertThat(nullUser).isNull();

        JobSearchHistory blankQuery = historyService.recordSearch(42L, "   ", null, null, null, null, 0);
        assertThat(blankQuery).isNull();

        JobSearchHistory nullQuery = historyService.recordSearch(42L, null, null, null, null, null, 0);
        assertThat(nullQuery).isNull();

        verifyNoInteractions(historyRepository);
    }

    @Test
    @DisplayName("recordSearch: safely truncates fields that exceed column length constraints")
    void recordSearch_truncatesOverlyLongStringsSafely() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(sampleUser));
        when(historyRepository.save(any(JobSearchHistory.class))).thenAnswer(inv -> inv.getArgument(0));

        String hugeQuery = "A".repeat(300);
        String hugeLocation = "B".repeat(300);
        String hugeArrangement = "C".repeat(60);
        String hugeExp = "D".repeat(60);
        String hugeProvider = "E".repeat(120);

        JobSearchHistory result = historyService.recordSearch(
                42L, hugeQuery, hugeLocation, hugeArrangement, hugeExp, hugeProvider, 5
        );

        assertThat(result).isNotNull();
        assertThat(result.getQuery()).hasSize(255);
        assertThat(result.getLocation()).hasSize(255);
        assertThat(result.getWorkArrangement()).hasSize(50);
        assertThat(result.getExperienceLevel()).hasSize(50);
        assertThat(result.getProviderUsed()).hasSize(100);
    }

    @Test
    @DisplayName("getSearchHistory: retrieves records for target user in descending chronological order")
    void getSearchHistory_queriesUserRecordsInDescendingOrder() {
        Pageable pageable = PageRequest.of(0, 10);
        JobSearchHistory h1 = new JobSearchHistory(sampleUser, "Java Developer", null, null, null, "remotive", 10);
        JobSearchHistory h2 = new JobSearchHistory(sampleUser, "Backend Architect", null, null, null, "all", 5);

        when(historyRepository.findByUserIdOrderBySearchedAtDesc(42L, pageable))
                .thenReturn(List.of(h1, h2));

        List<JobSearchHistory> history = historyService.getSearchHistory(42L, pageable);

        assertThat(history).hasSize(2);
        assertThat(history.get(0).getQuery()).isEqualTo("Java Developer");
        assertThat(history.get(1).getQuery()).isEqualTo("Backend Architect");
        verify(historyRepository).findByUserIdOrderBySearchedAtDesc(42L, pageable);
    }

    @Test
    @DisplayName("getSearchHistory: null userId safely returns empty list")
    void getSearchHistory_nullUser_returnsEmptyList() {
        List<JobSearchHistory> history = historyService.getSearchHistory(null, PageRequest.of(0, 10));
        assertThat(history).isEmpty();
        verifyNoInteractions(historyRepository);
    }

    @Test
    @DisplayName("deleteSearchHistoryForUser: deletes records for specified user only")
    void deleteSearchHistoryForUser_deletesOnlyTargetUserRecords() {
        historyService.deleteSearchHistoryForUser(42L);
        verify(historyRepository, times(1)).deleteByUserId(42L);
    }

    @Test
    @DisplayName("Multi-user isolation: User A and User B have separate history streams")
    void twoDifferentUsers_dataIsolation_cannotSeeEachOthersHistory() {
        User userB = new User("other@careeriq.com", "Other User", null, "pw", "USER");
        userB.setId(99L);

        Pageable pageable = PageRequest.of(0, 10);
        when(historyRepository.findByUserIdOrderBySearchedAtDesc(42L, pageable))
                .thenReturn(List.of(new JobSearchHistory(sampleUser, "DevOps", null, null, null, "remotive", 3)));
        when(historyRepository.findByUserIdOrderBySearchedAtDesc(99L, pageable))
                .thenReturn(List.of(new JobSearchHistory(userB, "Data Scientist", null, null, null, "all", 12)));

        List<JobSearchHistory> historyA = historyService.getSearchHistory(42L, pageable);
        List<JobSearchHistory> historyB = historyService.getSearchHistory(99L, pageable);

        assertThat(historyA).hasSize(1);
        assertThat(historyA.get(0).getQuery()).isEqualTo("DevOps");

        assertThat(historyB).hasSize(1);
        assertThat(historyB.get(0).getQuery()).isEqualTo("Data Scientist");

        verify(historyRepository).findByUserIdOrderBySearchedAtDesc(42L, pageable);
        verify(historyRepository).findByUserIdOrderBySearchedAtDesc(99L, pageable);
    }

    @Test
    @DisplayName("Transaction configuration: recordSearch enforces Propagation.REQUIRES_NEW")
    void recordSearch_transactionPropagation_isRequiresNew() throws NoSuchMethodException {
        Method methodWithId = JobSearchHistoryService.class.getMethod(
                "recordSearch", Long.class, String.class, String.class, String.class, String.class, String.class, int.class
        );
        Transactional txWithId = methodWithId.getAnnotation(Transactional.class);
        assertThat(txWithId).isNotNull();
        assertThat(txWithId.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
        assertThat(txWithId.readOnly()).isFalse();

        Method methodWithUser = JobSearchHistoryService.class.getMethod(
                "recordSearch", User.class, String.class, String.class, String.class, String.class, String.class, int.class
        );
        Transactional txWithUser = methodWithUser.getAnnotation(Transactional.class);
        assertThat(txWithUser).isNotNull();
        assertThat(txWithUser.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
        assertThat(txWithUser.readOnly()).isFalse();
    }

    @Test
    @DisplayName("Transaction configuration: getSearchHistory enforces readOnly = true")
    void getSearchHistory_transaction_isReadOnly() throws NoSuchMethodException {
        Method method = JobSearchHistoryService.class.getMethod("getSearchHistory", Long.class, Pageable.class);
        Transactional tx = method.getAnnotation(Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.readOnly()).isTrue();
    }
}
