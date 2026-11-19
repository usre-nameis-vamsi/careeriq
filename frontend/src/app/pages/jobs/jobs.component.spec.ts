import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { JobsComponent } from './jobs.component';
import { JobService } from '../../core/services/job.service';
import { ResumeService } from '../../core/services/resume.service';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { JobPosting } from '../../core/models/job.model';

describe('JobsComponent - Application Modal & Viewport Management', () => {
  let component: JobsComponent;
  let fixture: ComponentFixture<JobsComponent>;
  let jobServiceSpy: any;
  let resumeServiceSpy: any;
  let routerSpy: any;

  const mockJobPosting: JobPosting = {
    id: 101,
    externalJobId: 'ext-101',
    providerName: 'Remotive',
    title: 'Senior Java Backend Engineer',
    company: 'FinTech Cloud',
    location: 'Bengaluru, India',
    workArrangement: 'HYBRID',
    employmentType: 'Full-time',
    experienceLevel: 'Senior',
    salaryRange: '₹35 - ₹45 LPA',
    description: 'Lead backend microservices in Java 21, Spring Boot 3, and PostgreSQL.',
    requiredSkills: ['Java 21', 'Spring Boot', 'PostgreSQL'],
    preferredSkills: ['Kafka', 'Docker'],
    applicationUrl: 'https://careers.fintechcloud.com/apply/101',
    status: 'ACTIVE',
    isSaved: false,
    isApplied: false
  };

  beforeEach(async () => {
    jobServiceSpy = {
      searchLiveJobs: () => of({ jobs: [mockJobPosting], totalResults: 1, totalPages: 1 }),
      searchJobs: () => of({ jobs: [mockJobPosting], totalResults: 1, totalPages: 1 }),
      getSearchHistory: () => of([]),
      getSavedJobs: () => of([]),
      getProviderStatuses: () => of([]),
      applyForPosting: () => of({ id: 1, jobUrl: 'https://careers.fintechcloud.com/apply/101' })
    };

    resumeServiceSpy = {
      getResumes: () => of([])
    };

    routerSpy = {
      navigate: () => Promise.resolve(true),
      url: '/jobs'
    };

    await TestBed.configureTestingModule({
      imports: [JobsComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: JobService, useValue: jobServiceSpy },
        { provide: ResumeService, useValue: resumeServiceSpy },
        { provide: Router, useValue: routerSpy }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(JobsComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => {
    document.body.style.overflow = '';
    document.body.style.paddingRight = '';
  });

  it('should create JobsComponent', () => {
    expect(component).toBeTruthy();
  });

  it('should open Track Job Application modal and lock background scroll', () => {
    expect(component.showApplyModal).toBe(false);
    expect(document.body.style.overflow).not.toBe('hidden');

    component.openApplyModal(mockJobPosting);

    expect(component.showApplyModal).toBe(true);
    expect(component.applyTargetJob).toEqual(mockJobPosting);
    expect(component.applyExpectedSalary).toBe('₹35 - ₹45 LPA');
    expect(document.body.style.overflow).toBe('hidden');
  });

  it('should close Track Job Application modal and restore background scroll', () => {
    component.openApplyModal(mockJobPosting);
    expect(component.showApplyModal).toBe(true);
    expect(document.body.style.overflow).toBe('hidden');

    component.closeApplyModal();

    expect(component.showApplyModal).toBe(false);
    expect(component.applyTargetJob).toBeNull();
    expect(document.body.style.overflow).toBe('');
  });

  it('should close Track Job Application modal on Escape key press', () => {
    component.openApplyModal(mockJobPosting);
    expect(component.showApplyModal).toBe(true);

    component.handleEscapeKey();

    expect(component.showApplyModal).toBe(false);
    expect(document.body.style.overflow).toBe('');
  });

  it('should unlock body scroll upon component destruction', () => {
    component.openApplyModal(mockJobPosting);
    expect(document.body.style.overflow).toBe('hidden');

    component.ngOnDestroy();
    expect(document.body.style.overflow).toBe('');
  });

  it('should render Track Job Application modal outside .jobs-page in the DOM tree', () => {
    component.openApplyModal(mockJobPosting);
    fixture.detectChanges();

    const jobsPageEl = fixture.nativeElement.querySelector('.jobs-page');
    expect(jobsPageEl).toBeTruthy();
    expect(jobsPageEl.classList.contains('animate-fade-in')).toBe(false);

    const backdropEl = fixture.nativeElement.querySelector('.modal-backdrop');
    expect(backdropEl).toBeTruthy();
    // Verify backdrop is NOT a child of .jobs-page (preventing ancestor transform clipping)
    expect(jobsPageEl.contains(backdropEl)).toBe(false);

    const dialogEl = backdropEl.querySelector('.modal-dialog');
    expect(dialogEl).toBeTruthy();
    const headerEl = dialogEl.querySelector('.modal-header');
    expect(headerEl).toBeTruthy();
    const bodyEl = dialogEl.querySelector('.modal-body');
    expect(bodyEl).toBeTruthy();
    const footerEl = dialogEl.querySelector('.modal-footer');
    expect(footerEl).toBeTruthy();
  });

  it('should submit application and persist applied state', () => {
    component.openApplyModal(mockJobPosting);
    component.applyExpectedSalary = '₹40 LPA';
    component.applyNotes = 'Looking forward to hearing from you.';
    fixture.detectChanges();

    component.submitApplication();

    expect(mockJobPosting.isApplied).toBe(true);
    expect(component.showApplyModal).toBe(false);
  });

  describe('Special Characters & Authentic URL Preservation', () => {
    const specialCharacterJobs: JobPosting[] = [
      {
        id: 201,
        externalJobId: 'adz-201',
        providerName: 'Adzuna',
        title: 'R&D/PRODUCT DVL ENGINEER II',
        company: 'Deutsche Bank',
        location: 'Bengaluru, India',
        workArrangement: 'HYBRID',
        employmentType: 'Full-time',
        experienceLevel: 'Mid-Senior',
        salaryRange: '₹28 - ₹38 LPA',
        description: 'Lead engineering for R&D products.',
        requiredSkills: ['Java', 'C++', 'Algorithms'],
        preferredSkills: ['Spring Boot'],
        applicationUrl: 'https://www.adzuna.in/land/ad/4912345678?se=abc123xyz&amp;utm_medium=api&amp;v=1',
        canonicalUrl: 'https://www.adzuna.in/land/ad/4912345678?se=abc123xyz&amp;utm_medium=api&amp;v=1',
        status: 'ACTIVE',
        isSaved: false,
        isApplied: false
      },
      {
        id: 202,
        externalJobId: 'adz-202',
        providerName: 'Adzuna',
        title: 'Senior Java Developer',
        company: 'Infosys',
        location: 'Hyderabad, India',
        workArrangement: 'HYBRID',
        employmentType: 'Full-time',
        experienceLevel: 'Senior',
        salaryRange: '₹22 - ₹30 LPA',
        description: 'Senior Java backend development.',
        requiredSkills: ['Java', 'Spring'],
        preferredSkills: ['Microservices'],
        applicationUrl: 'https://careers.infosys.com/job/senior-java-developer?source=adzuna',
        canonicalUrl: 'https://careers.infosys.com/job/senior-java-developer',
        status: 'ACTIVE',
        isSaved: false,
        isApplied: false
      },
      {
        id: 203,
        externalJobId: 'rem-203',
        providerName: 'Remotive',
        title: 'C++ Software Engineer',
        company: 'Quant Trading Co',
        location: 'Worldwide Remote',
        workArrangement: 'REMOTE',
        employmentType: 'Full-time',
        experienceLevel: 'Senior',
        salaryRange: '$160,000 - $220,000',
        description: 'High-frequency trading engine in C++20.',
        requiredSkills: ['C++', 'Linux', 'Multithreading'],
        preferredSkills: ['Low Latency'],
        applicationUrl: 'https://remotive.com/job/cpp-software-engineer-101',
        canonicalUrl: 'https://remotive.com/job/cpp-software-engineer-101',
        status: 'ACTIVE',
        isSaved: false,
        isApplied: false
      },
      {
        id: 204,
        externalJobId: 'adz-204',
        providerName: 'Adzuna',
        title: 'Full-Stack Developer (Java/Angular)',
        company: 'TCS',
        location: 'Pune, India',
        workArrangement: 'ONSITE',
        employmentType: 'Full-time',
        experienceLevel: 'Mid-Senior',
        salaryRange: '₹18 - ₹26 LPA',
        description: 'Full stack development with Java and Angular.',
        requiredSkills: ['Java', 'Angular', 'TypeScript'],
        preferredSkills: ['RxJS'],
        applicationUrl: 'https://www.adzuna.in/land/ad/7891011?se=xyz&utm_source=adzuna',
        canonicalUrl: 'https://www.adzuna.in/land/ad/7891011',
        status: 'ACTIVE',
        isSaved: false,
        isApplied: false
      },
      {
        id: 205,
        externalJobId: 'rem-205',
        providerName: 'Remotive',
        title: 'DevOps Engineer - AWS & Azure',
        company: 'CloudOps Global',
        location: 'Worldwide Remote',
        workArrangement: 'REMOTE',
        employmentType: 'Full-time',
        experienceLevel: 'Senior',
        salaryRange: '$130,000 - $170,000',
        description: 'Multi-cloud DevOps on AWS and Azure.',
        requiredSkills: ['AWS', 'Azure', 'Kubernetes', 'Terraform'],
        preferredSkills: ['CI/CD'],
        applicationUrl: 'https://remotive.com/job/devops-aws-azure-202',
        canonicalUrl: 'https://remotive.com/job/devops-aws-azure-202',
        status: 'ACTIVE',
        isSaved: false,
        isApplied: false
      },
      {
        id: 206,
        externalJobId: 'loc-206',
        providerName: 'Local Database Jobs',
        title: 'Software Engineer, Backend',
        company: 'Stripe India',
        location: 'Bengaluru, India',
        workArrangement: 'HYBRID',
        employmentType: 'Full-time',
        experienceLevel: 'Mid-Senior',
        salaryRange: '₹32 - ₹42 LPA',
        description: 'Payment systems and ledger backend.',
        requiredSkills: ['Java', 'Distributed Systems'],
        preferredSkills: ['PostgreSQL'],
        applicationUrl: 'https://stripe.com/jobs/listing/software-engineer-backend-india/901',
        canonicalUrl: 'https://stripe.com/jobs/listing/software-engineer-backend-india/901',
        status: 'ACTIVE',
        isSaved: false,
        isApplied: false
      }
    ];

    it('should sanitize and clean URLs while preserving authentic query parameters', () => {
      // Unescapes &amp; to &
      const adzunaUrl = 'https://www.adzuna.in/land/ad/4912345678?se=abc123xyz&amp;utm_medium=api&amp;v=1';
      expect(component.getSafeUrl(adzunaUrl)).toBe('https://www.adzuna.in/land/ad/4912345678?se=abc123xyz&utm_medium=api&v=1');

      // Preserves valid complex paths and characters
      expect(component.getSafeUrl('https://remotive.com/job/cpp-software-engineer-101')).toBe('https://remotive.com/job/cpp-software-engineer-101');
      expect(component.getSafeUrl('https://stripe.com/jobs/listing/software-engineer-backend-india/901')).toBe('https://stripe.com/jobs/listing/software-engineer-backend-india/901');
    });

    it('should reject generic fallback search and homepage URLs', () => {
      expect(component.getSafeUrl('https://careeriq.com/jobs')).toBeNull();
      expect(component.getSafeUrl('http://careeriq.com/jobs')).toBeNull();
      expect(component.getSafeUrl('https://remotive.com')).toBeNull();
      expect(component.getSafeUrl('https://remotive.com/')).toBeNull();
      expect(component.getSafeUrl('http://remotive.com')).toBeNull();
      expect(component.getSafeUrl('https://www.adzuna.in')).toBeNull();
      expect(component.getSafeUrl('https://www.adzuna.in/')).toBeNull();
      expect(component.getSafeUrl('https://www.adzuna.com')).toBeNull();
      expect(component.getSafeUrl('https://api.adzuna.com')).toBeNull();
      expect(component.getSafeUrl('')).toBeNull();
      expect(component.getSafeUrl(null)).toBeNull();
      expect(component.getSafeUrl('javascript:alert(1)')).toBeNull();
    });

    specialCharacterJobs.forEach((job) => {
      it(`should preserve exact title and external URL for: ${job.title} at ${job.company}`, () => {
        component.openApplyModal(job);
        fixture.detectChanges();

        expect(component.showApplyModal).toBe(true);
        expect(component.applyTargetJob).toBe(job);
        expect(component.applyTargetJob?.title).toBe(job.title);
        expect(component.applyTargetJob?.company).toBe(job.company);

        const safeUrl = component.getSafeUrl(job.applicationUrl);
        expect(safeUrl).toBeTruthy();
        expect(safeUrl).not.toContain('&amp;');
        expect(safeUrl?.toLowerCase()).not.toBe('https://careeriq.com/jobs');

        const modalDialog = fixture.nativeElement.querySelector('.modal-dialog');
        expect(modalDialog).toBeTruthy();
        const subtitle = modalDialog.querySelector('.modal-subtitle');
        expect(subtitle.textContent).toContain(job.title);
        expect(subtitle.textContent).toContain(job.company);

        const destLink = modalDialog.querySelector('.dest-url-link');
        expect(destLink).toBeTruthy();
        expect(destLink.getAttribute('href')).toBe(safeUrl);
      });
    });

    it('should render unavailable warning and internal save button when job has no external URL', () => {
      const jobWithoutUrl: JobPosting = {
        id: 301,
        externalJobId: 'int-301',
        providerName: 'Internal Network',
        title: 'Lead Architect',
        company: 'Stealth Startup',
        location: 'Bengaluru, India',
        workArrangement: 'HYBRID',
        employmentType: 'Full-time',
        experienceLevel: 'Lead',
        description: 'Confidential executive role.',
        requiredSkills: ['Architecture'],
        preferredSkills: [],
        applicationUrl: undefined,
        canonicalUrl: undefined,
        status: 'ACTIVE',
        isSaved: false,
        isApplied: false
      };

      component.openApplyModal(jobWithoutUrl);
      fixture.detectChanges();

      const modalDialog = fixture.nativeElement.querySelector('.modal-dialog');
      const unavailableBox = modalDialog.querySelector('.destination-unavailable-box');
      expect(unavailableBox).toBeTruthy();
      expect(unavailableBox.textContent).toContain('Direct External Portal Link Unavailable');

      const destLink = modalDialog.querySelector('.dest-url-link');
      expect(destLink).toBeFalsy();

      const submitBtn = modalDialog.querySelector('.btn-primary');
      expect(submitBtn.textContent.trim()).toBe('Save Application');
    });

    it('should save application internally without navigating or opening search page when URL is unavailable', () => {
      const jobWithoutUrl: JobPosting = {
        id: 302,
        externalJobId: 'int-302',
        providerName: 'Internal Network',
        title: 'Platform Specialist',
        company: 'FinTech Core',
        location: 'Remote',
        workArrangement: 'REMOTE',
        employmentType: 'Full-time',
        experienceLevel: 'Mid-Senior',
        description: 'Internal platform role.',
        requiredSkills: ['Kubernetes'],
        preferredSkills: [],
        applicationUrl: undefined,
        canonicalUrl: undefined,
        status: 'ACTIVE',
        isSaved: false,
        isApplied: false
      };

      jobServiceSpy.applyForPosting = () => of({ id: 99, jobUrl: null });

      component.openApplyModal(jobWithoutUrl);
      fixture.detectChanges();

      component.submitApplication();

      expect(jobWithoutUrl.isApplied).toBe(true);
      expect(component.showApplyModal).toBe(false);
      expect(component.fallbackApplicationUrl).toBeNull();
      expect(component.successMessage).toContain('saved to your pipeline');
      expect(component.successMessage).toContain('unavailable');
    });
  });
});
