import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { ResumeIntelligenceService } from './resume-intelligence.service';
import { ApiService } from './api.service';
import { ResumeIntelligenceSummary, ResumeAnalysisResponse, JobMatchResponse, OptimizationSuggestion, SkillGapResponse } from '../models/resume-intelligence.model';

describe('ResumeIntelligenceService', () => {
  let service: ResumeIntelligenceService;
  let httpTestingController: HttpTestingController;
  let apiService: ApiService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        ResumeIntelligenceService,
        ApiService,
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });
    service = TestBed.inject(ResumeIntelligenceService);
    apiService = TestBed.inject(ApiService);
    httpTestingController = TestBed.inject(HttpTestingController);

    // Flush ApiService health check
    const req = httpTestingController.match(`${apiService.apiBaseUrl}/health`);
    req.forEach(r => r.flush({ status: 'UP' }));
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should fetch resume intelligence summary', () => {
    const mockSummary: ResumeIntelligenceSummary = {
      resumeId: 1,
      resumeTitle: 'Senior Java',
      candidateName: 'Alex Morgan',
      targetRole: 'Senior Backend Engineer',
      extractionStatus: 'COMPLETED',
      hasDocumentFile: true,
      latestOverallAtsScore: 88,
      totalAnalysesCount: 3,
      pendingOptimizationsCount: 2,
      detectedTopSkills: ['Java', 'Spring Boot', 'PostgreSQL']
    };

    service.getResumeSummary(1).subscribe(res => {
      expect(res.resumeId).toBe(1);
      expect(res.latestOverallAtsScore).toBe(88);
      expect(res.candidateName).toBe('Alex Morgan');
    });

    const req = httpTestingController.expectOne(`${apiService.apiBaseUrl}/resumes/1/intelligence`);
    expect(req.request.method).toBe('GET');
    req.flush(mockSummary);
  });

  it('should trigger resume analysis', () => {
    const mockResponse: Partial<ResumeAnalysisResponse> = {
      id: 10,
      resumeId: 1,
      analysisMode: 'GENERAL',
      status: 'COMPLETED',
      overallAtsScore: 84
    };

    service.analyzeResume(1, { analysisMode: 'GENERAL' }).subscribe(res => {
      expect(res.id).toBe(10);
      expect(res.overallAtsScore).toBe(84);
    });

    const req = httpTestingController.expectOne(`${apiService.apiBaseUrl}/resumes/1/analyze`);
    expect(req.request.method).toBe('POST');
    req.flush(mockResponse);
  });

  it('should accept optimization suggestion', () => {
    const mockSuggestion: Partial<OptimizationSuggestion> = {
      id: 5,
      resumeId: 1,
      status: 'ACCEPTED'
    };

    service.acceptOptimization(1, 5).subscribe(res => {
      expect(res.status).toBe('ACCEPTED');
    });

    const req = httpTestingController.expectOne(`${apiService.apiBaseUrl}/resumes/1/optimize/5/accept`);
    expect(req.request.method).toBe('POST');
    req.flush(mockSuggestion);
  });
});
