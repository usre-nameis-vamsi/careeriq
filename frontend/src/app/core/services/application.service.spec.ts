import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { ApplicationService } from './application.service';
import { ApplicationDto, ApplicationCreateRequest } from '../models/application.model';

describe('ApplicationService', () => {
  let service: ApplicationService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        ApplicationService,
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });
    service = TestBed.inject(ApplicationService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should fetch applications filtered by stage', () => {
    const mockApps: ApplicationDto[] = [
      {
        id: 1,
        company: 'Atlassian',
        roleTitle: 'Senior Backend Engineer',
        stage: 'APPLIED',
        salary: '₹50L'
      }
    ];

    service.getApplications('APPLIED', 'Atlassian').subscribe(apps => {
      expect(apps.length).toBe(1);
      expect(apps[0].stage).toBe('APPLIED');
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/applications?stage=APPLIED&search=Atlassian');
    expect(req.request.method).toBe('GET');
    req.flush(mockApps);
  });

  it('should update stage', () => {
    const updatedApp: ApplicationDto = {
      id: 1,
      company: 'Atlassian',
      roleTitle: 'Senior Backend Engineer',
      stage: 'TECHNICAL_INTERVIEW'
    };

    service.updateStage(1, { stage: 'TECHNICAL_INTERVIEW', note: 'Passed recruiter screen' }).subscribe(res => {
      expect(res.stage).toBe('TECHNICAL_INTERVIEW');
    });

    const req = httpTestingController.expectOne('http://localhost:8080/api/applications/1/stage');
    expect(req.request.method).toBe('PATCH');
    req.flush(updatedApp);
  });
});
