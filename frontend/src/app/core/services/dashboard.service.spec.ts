import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { DashboardService } from './dashboard.service';
import { DashboardSummaryDto } from '../models/dashboard.model';

describe('DashboardService', () => {
  let service: DashboardService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        DashboardService,
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });
    service = TestBed.inject(DashboardService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should fetch dashboard summary', () => {
    const mockSummary: DashboardSummaryDto = {
      totalResumes: 3,
      totalJobs: 12,
      savedJobsCount: 4,
      totalApplications: 7,
      activeApplications: 5,
      interviewStageApplications: 2,
      offerCount: 1,
      totalMatchAnalyses: 8,
      averageAtsScore: 84,
      interviewQuestionsCompleted: 15,
      totalInterviewQuestions: 22,
      interviewCompletionRate: 68
    };

    service.getSummary().subscribe(s => {
      expect(s.totalResumes).toBe(3);
      expect(s.averageAtsScore).toBe(84);
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/dashboard/summary');
    expect(req.request.method).toBe('GET');
    req.flush(mockSummary);
  });
});
