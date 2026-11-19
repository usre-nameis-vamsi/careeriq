import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { MatchAnalysisService } from './match-analysis.service';
import { MatchAnalysisRequest, MatchAnalysisResponse } from '../models/match-analysis.model';

describe('MatchAnalysisService', () => {
  let service: MatchAnalysisService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        MatchAnalysisService,
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });
    service = TestBed.inject(MatchAnalysisService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should run match analysis', () => {
    const request: MatchAnalysisRequest = {
      resumeId: 1,
      jobDescription: 'Looking for Java Spring Boot and PostgreSQL engineer'
    };

    const mockResponse: MatchAnalysisResponse = {
      id: 10,
      resumeId: 1,
      overallScore: 88,
      technicalSkillsScore: 90,
      keywordCoverageScore: 85,
      experienceScore: 88,
      matchedSkills: ['Java', 'Spring Boot', 'PostgreSQL'],
      missingSkills: ['Kafka'],
      matchedKeywords: ['Java', 'Spring Boot'],
      missingKeywords: ['Docker'],
      strengths: ['Strong core stack alignment'],
      weaknesses: ['Add container experience'],
      actionableRecommendations: ['Highlight Docker projects'],
      suggestedBulletPoints: ['Engineered Spring Boot microservices'],
      analyzedAt: '2026-10-30T10:00:00Z'
    };

    service.runAnalysis(request).subscribe(res => {
      expect(res.overallScore).toBe(88);
      expect(res.matchedSkills.length).toBe(3);
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/match-analysis');
    expect(req.request.method).toBe('POST');
    req.flush(mockResponse);
  });
});
