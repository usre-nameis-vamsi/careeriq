import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { ResumeService } from './resume.service';
import { Resume, ResumeCountResponse, ExtractionStatus } from '../models/resume.model';

describe('ResumeService', () => {
  let service: ResumeService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        ResumeService,
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });
    service = TestBed.inject(ResumeService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should get resume count', () => {
    const mockCount: ResumeCountResponse = { count: 5 };

    service.getResumeCount().subscribe(res => {
      expect(res.count).toBe(5);
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/resumes/count');
    expect(req.request.method).toBe('GET');
    req.flush(mockCount);
  });

  it('should get resumes list with search query', () => {
    const mockResumes: Resume[] = [
      {
        id: 1,
        title: 'Backend Dev Resume',
        candidateName: 'Jane Doe',
        candidateEmail: 'jane@example.com',
        targetRole: 'Java Developer',
        skills: 'Java, Spring Boot',
        experienceYears: 4,
        extractionStatus: 'COMPLETED',
        hasFile: true,
        createdAt: '2026-10-30T10:00:00Z',
        updatedAt: '2026-10-30T10:00:00Z'
      }
    ];

    service.getResumes('Java', 'COMPLETED').subscribe(resumes => {
      expect(resumes.length).toBe(1);
      expect(resumes[0].title).toBe('Backend Dev Resume');
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/resumes?search=Java&status=COMPLETED');
    expect(req.request.method).toBe('GET');
    req.flush(mockResumes);
  });

  it('should delete resume', () => {
    service.deleteResume(1).subscribe();

    const req = httpTestingController.expectOne('http://localhost:8080/api/resumes/1');
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });
});
