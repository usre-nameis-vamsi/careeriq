import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { JobService } from './job.service';
import {
  Job,
  JobCreateRequest,
  JobSearchResponse,
  JobProviderStatus,
  JobMatchAnalysisResult,
  JobRecommendation,
  MarketOverview
} from '../models/job.model';

describe('JobService', () => {
  let service: JobService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        JobService,
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });
    service = TestBed.inject(JobService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should fetch jobs with query params (preserved CRUD)', () => {
    const mockJobs: Job[] = [
      {
        id: 1,
        title: 'Java Backend Engineer',
        company: 'Stripe',
        description: 'Building payment infrastructure',
        isRemote: true,
        isSaved: false
      }
    ];

    service.getJobs({ keyword: 'Java', type: 'Full-time' }).subscribe(jobs => {
      expect(jobs.length).toBe(1);
      expect(jobs[0].company).toBe('Stripe');
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/jobs?query=Java&employmentType=Full-time');
    expect(req.request.method).toBe('GET');
    req.flush(mockJobs);
  });

  it('should create a new job (preserved CRUD)', () => {
    const newJobReq: JobCreateRequest = {
      title: 'Cloud Architect',
      company: 'Google',
      description: 'Designing cloud platforms'
    };

    const createdJob: Job = {
      id: 2,
      ...newJobReq,
      isSaved: false
    };

    service.createJob(newJobReq).subscribe(job => {
      expect(job.id).toBe(2);
      expect(job.title).toBe('Cloud Architect');
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/jobs');
    expect(req.request.method).toBe('POST');
    req.flush(createdJob);
  });

  // =========================================================================
  // Phase 4.3 Tests: Live Job Intelligence
  // =========================================================================

  it('should search live jobs with search criteria', () => {
    const mockResponse: JobSearchResponse = {
      jobs: [
        {
          id: 101,
          title: 'Senior Java Engineer',
          company: 'Acme Corp',
          location: 'Remote, US',
          workArrangement: 'REMOTE',
          employmentType: 'Full-time',
          experienceLevel: 'Senior',
          description: 'Spring Boot microservices',
          requiredSkills: ['Java', 'Spring Boot', 'PostgreSQL'],
          preferredSkills: ['Kubernetes', 'AWS'],
          providerName: 'Remotive',
          externalJobId: 'rem-101',
          applicationUrl: 'https://example.com/apply',
          postedDate: '2026-11-04T10:00:00Z',
          lastVerifiedAt: '2026-11-04T10:00:00Z',
          status: 'ACTIVE',
          isSaved: false,
          isApplied: false
        }
      ],
      totalResults: 1,
      page: 1,
      limit: 15,
      totalPages: 1,
      providerAttribution: 'Remotive API',
      isLiveFeed: true,
      lastVerifiedAt: '2026-11-04T10:00:00Z'
    };

    service.searchLiveJobs({ query: 'Java', workArrangement: 'REMOTE', page: 1, limit: 15 }).subscribe(res => {
      expect(res.totalResults).toBe(1);
      expect(res.jobs[0].title).toBe('Senior Java Engineer');
      expect(res.isLiveFeed).toBe(true);
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/jobs/search?query=Java&workArrangement=REMOTE&page=1&limit=15');
    expect(req.request.method).toBe('GET');
    req.flush(mockResponse);
  });

  it('should get job provider diagnostic statuses', () => {
    const mockStatuses: JobProviderStatus[] = [
      {
        providerId: 'remotive',
        providerName: 'Remotive',
        configured: true,
        status: 'AVAILABLE',
        message: 'Operational',
        requiresApiKey: false,
        missingCredentials: [],
        lastCheckedAt: '2026-11-04T12:00:00Z'
      },
      {
        providerId: 'adzuna',
        providerName: 'Adzuna',
        configured: false,
        status: 'NOT_CONFIGURED',
        message: 'Missing credentials',
        requiresApiKey: true,
        missingCredentials: ['ADZUNA_APP_ID', 'ADZUNA_APP_KEY'],
        lastCheckedAt: '2026-11-04T12:00:00Z'
      }
    ];

    service.getProviderStatuses().subscribe(statuses => {
      expect(statuses.length).toBe(2);
      expect(statuses[0].providerId).toBe('remotive');
      expect(statuses[1].configured).toBe(false);
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/jobs/providers/status');
    expect(req.request.method).toBe('GET');
    req.flush(mockStatuses);
  });

  it('should match resume with a specific job', () => {
    const mockMatchResult: JobMatchAnalysisResult = {
      jobId: 10,
      resumeId: 5,
      jobTitle: 'Backend Developer',
      companyName: 'TechCorp',
      overallMatchScore: 82,
      skillsMatchScore: 85,
      experienceRelevanceScore: 80,
      keywordAlignmentScore: 80,
      educationAlignmentScore: 90,
      mandatoryCoverageScore: 80,
      preferredCoverageScore: 75,
      scoreCalculationExplanation: 'Calculated using 35/25/20/10/10 weighted formula',
      requirements: [
        {
          requirement: 'Java',
          requirementType: 'MANDATORY',
          matchStatus: 'MATCHED',
          supportingEvidence: '5 years of Java backend development',
          explanation: 'Demonstrated proficiency in Java microservices',
          recommendedAction: 'Highlight Java architecture projects'
        },
        {
          requirement: 'Kafka',
          requirementType: 'PREFERRED',
          matchStatus: 'NOT_FOUND_IN_RESUME',
          supportingEvidence: 'Requirement not identified in provided resume text',
          explanation: 'No direct mention of Kafka',
          recommendedAction: 'Consider mentioning any message queue or Kafka experience'
        }
      ],
      matchingSkills: ['Java', 'Spring Boot'],
      missingSkills: ['Kafka'],
      learningRecommendations: ['Gain familiarity with Apache Kafka event streaming'],
      createdAt: '2026-11-04T12:00:00Z'
    };

    service.matchResumeWithJob(10, 5).subscribe(result => {
      expect(result.overallMatchScore).toBe(82);
      expect(result.requirements[1].matchStatus).toBe('NOT_FOUND_IN_RESUME');
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/jobs/10/match-resume?resumeId=5');
    expect(req.request.method).toBe('POST');
    req.flush(mockMatchResult);
  });

  it('should get personalized job recommendations for resume', () => {
    const mockRecs: JobRecommendation[] = [
      {
        jobId: 15,
        externalJobId: 'ext-15',
        title: 'Full Stack Engineer',
        company: 'Stripe',
        location: 'Remote',
        workArrangement: 'REMOTE',
        matchPercentage: 88,
        category: 'STRONG_MATCH',
        recommendationReason: 'Candidate possesses 8 of 9 required skills',
        matchingSkills: ['Java', 'Angular', 'PostgreSQL'],
        criticalMissingSkills: ['Docker'],
        applicationPriority: 'HIGH',
        providerName: 'Remotive',
        isSaved: false
      }
    ];

    service.getRecommendations(5, 10).subscribe(recs => {
      expect(recs.length).toBe(1);
      expect(recs[0].category).toBe('STRONG_MATCH');
      expect(recs[0].matchPercentage).toBe(88);
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/jobs/recommendations?limit=10&resumeId=5');
    expect(req.request.method).toBe('GET');
    req.flush(mockRecs);
  });

  it('should get market overview analytics', () => {
    const mockOverview: MarketOverview = {
      sampleSize: 100,
      collectionPeriod: 'Last 30 days',
      topLanguages: [{ skillName: 'Java', count: 45, percentage: 45, category: 'LANGUAGE' }],
      topFrameworks: [{ skillName: 'Spring Boot', count: 40, percentage: 40, category: 'FRAMEWORK' }],
      topCloudTools: [{ skillName: 'AWS', count: 35, percentage: 35, category: 'CLOUD' }],
      topDatabases: [{ skillName: 'PostgreSQL', count: 30, percentage: 30, category: 'DATABASE' }],
      topAiMlTools: [{ skillName: 'TensorFlow', count: 12, percentage: 12, category: 'AI_ML' }],
      remotePercentage: 85,
      disclaimer: 'Based on actual job requirements observed across open positions.',
      lastRefreshedAt: '2026-11-04T12:00:00Z',
      providerSources: ['Remotive']
    };

    service.getMarketOverview().subscribe(overview => {
      expect(overview.sampleSize).toBe(100);
      expect(overview.topLanguages[0].skillName).toBe('Java');
      expect(overview.providerSources).toContain('Remotive');
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/jobs/market/overview');
    expect(req.request.method).toBe('GET');
    req.flush(mockOverview);
  });

  it('should track job application', () => {
    service.applyForJob(10, { resumeId: 5, expectedSalary: '$120,000' }).subscribe(res => {
      expect(res.status).toBe('APPLIED');
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/jobs/10/apply');
    expect(req.request.method).toBe('POST');
    req.flush({ status: 'APPLIED', applicationId: 1, message: 'Application recorded' });
  });

  it('should save and unsave jobs', () => {
    service.saveJob(10).subscribe(res => {
      expect(res.saved).toBe(true);
    });
    const saveReq = httpTestingController.expectOne('http://localhost:8080/api/jobs/10/save');
    expect(saveReq.request.method).toBe('POST');
    saveReq.flush({ saved: true, message: 'Job saved' });

    service.unsaveJob(10).subscribe(res => {
      expect(res.saved).toBe(false);
    });
    const unsaveReq = httpTestingController.expectOne('http://localhost:8080/api/jobs/10/save');
    expect(unsaveReq.request.method).toBe('DELETE');
    unsaveReq.flush({ saved: false, message: 'Job removed from saved' });
  });
});
