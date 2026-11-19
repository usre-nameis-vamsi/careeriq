import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { InterviewService } from './interview.service';
import { QuestionDto, InterviewProgressDto } from '../models/interview.model';

describe('InterviewService', () => {
  let service: InterviewService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        InterviewService,
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });
    service = TestBed.inject(InterviewService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should fetch progress', () => {
    const mockProgress: InterviewProgressDto = {
      totalQuestions: 20,
      completedQuestions: 10,
      bookmarkedQuestions: 4,
      completionPercentage: 50,
      categoryProgress: { 'Java 21': 60 }
    };

    service.getProgress().subscribe(p => {
      expect(p.completionPercentage).toBe(50);
      expect(p.totalQuestions).toBe(20);
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/interview/progress');
    expect(req.request.method).toBe('GET');
    req.flush(mockProgress);
  });

  it('should toggle question bookmark', () => {
    const mockQuestion: QuestionDto = {
      id: 1,
      category: 'Java 21',
      difficulty: 'Senior',
      question: 'What are virtual threads?',
      answerSummary: 'User-mode lightweight threads',
      keyPoints: ['Loom', 'Non-blocking'],
      bookmarked: true,
      completed: false
    };

    service.toggleBookmark(1).subscribe(q => {
      expect(q.bookmarked).toBe(true);
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/interview/questions/1/bookmark');
    expect(req.request.method).toBe('POST');
    req.flush(mockQuestion);
  });
});
