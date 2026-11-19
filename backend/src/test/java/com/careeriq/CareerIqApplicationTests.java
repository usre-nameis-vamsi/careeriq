package com.careeriq;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import org.springframework.boot.test.mock.mockito.MockBean;
import com.careeriq.user.UserRepository;
import com.careeriq.user.UserProfileRepository;
import com.careeriq.user.UserPreferencesRepository;
import com.careeriq.interview.repository.UserSubsectionProgressRepository;
import com.careeriq.interview.repository.QuizAttemptRepository;
import com.careeriq.interview.repository.QuizAttemptAnswerRepository;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.job.repository.SavedJobRepository;
import com.careeriq.match.repository.MatchAnalysisRepository;
import com.careeriq.application.repository.ApplicationRepository;
import com.careeriq.application.repository.ApplicationHistoryRepository;
import com.careeriq.interview.repository.InterviewQuestionRepository;
import com.careeriq.interview.repository.BookmarkedQuestionRepository;
import com.careeriq.interview.repository.UserInterviewProgressRepository;
import com.careeriq.resume.intelligence.repository.ResumeAnalysisRepository;
import com.careeriq.resume.intelligence.repository.ResumeOptimizationRepository;
import com.careeriq.job.repository.JobSearchHistoryRepository;
import com.careeriq.job.repository.JobMatchAnalysisRepository;
import com.careeriq.job.repository.JobMarketSnapshotRepository;
import com.careeriq.job.provider.AdzunaJobProvider;
import com.careeriq.job.provider.JobProviderRegistry;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@EnableAutoConfiguration(exclude = {
        DataSourceAutoConfiguration.class,
        HibernateJpaAutoConfiguration.class,
        FlywayAutoConfiguration.class
})
@ActiveProfiles("test")
class CareerIqApplicationTests {

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private UserProfileRepository userProfileRepository;

    @MockBean
    private UserPreferencesRepository userPreferencesRepository;

    @MockBean
    private UserSubsectionProgressRepository userSubsectionProgressRepository;

    @MockBean
    private QuizAttemptRepository quizAttemptRepository;

    @MockBean
    private QuizAttemptAnswerRepository quizAttemptAnswerRepository;

    @MockBean
    private ResumeRepository resumeRepository;

    @MockBean
    private JobRepository jobRepository;

    @MockBean
    private SavedJobRepository savedJobRepository;

    @MockBean
    private MatchAnalysisRepository matchAnalysisRepository;

    @MockBean
    private ApplicationRepository applicationRepository;

    @MockBean
    private ApplicationHistoryRepository applicationHistoryRepository;

    @MockBean
    private InterviewQuestionRepository interviewQuestionRepository;

    @MockBean
    private BookmarkedQuestionRepository bookmarkedQuestionRepository;

    @MockBean
    private UserInterviewProgressRepository userInterviewProgressRepository;

    @MockBean
    private ResumeAnalysisRepository resumeAnalysisRepository;

    @MockBean
    private ResumeOptimizationRepository resumeOptimizationRepository;

    @MockBean
    private JobSearchHistoryRepository jobSearchHistoryRepository;

    @MockBean
    private JobMatchAnalysisRepository jobMatchAnalysisRepository;

    @MockBean
    private JobMarketSnapshotRepository jobMarketSnapshotRepository;

    @Autowired(required = false)
    private AdzunaJobProvider adzunaJobProvider;

    @Autowired(required = false)
    private JobProviderRegistry jobProviderRegistry;

    @Test
    @DisplayName("Context loads successfully")
    void contextLoads() {
        assertThat(adzunaJobProvider).isNotNull();
        assertThat(jobProviderRegistry).isNotNull();
    }

    @Test
    @DisplayName("Spring successfully creates and injects AdzunaJobProvider bean into registry")
    void adzunaJobProvider_isInstantiatedAndRegisteredAsBean() {
        assertThat(adzunaJobProvider).isNotNull();
        assertThat(adzunaJobProvider.getProviderId()).isEqualTo("adzuna");
        assertThat(adzunaJobProvider.getProviderName()).isEqualTo("Adzuna Job Search API");

        assertThat(jobProviderRegistry).isNotNull();
        assertThat(jobProviderRegistry.getProvider("adzuna")).isPresent();
        assertThat(jobProviderRegistry.getProvider("adzuna").get()).isSameAs(adzunaJobProvider);
        assertThat(jobProviderRegistry.getProvider("remotive")).isPresent();
        assertThat(jobProviderRegistry.getProvider("local")).isPresent();
    }
}
