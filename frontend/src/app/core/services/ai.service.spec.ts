import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { AiService } from './ai.service';
import { ApiService } from './api.service';
import { AiRequest, AiResponse, AiStatusResponse } from '../models/ai.model';

describe('AiService', () => {
  let service: AiService;
  let httpTestingController: HttpTestingController;
  let apiService: ApiService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        AiService,
        ApiService,
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });
    service = TestBed.inject(AiService);
    apiService = TestBed.inject(ApiService);
    httpTestingController = TestBed.inject(HttpTestingController);

    // Drain initial checkHealth call from ApiService constructor
    const req = httpTestingController.match(`${apiService.apiBaseUrl}/health`);
    req.forEach(r => r.flush({ status: 'UP' }));
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should fetch AI status', () => {
    const mockStatus: AiStatusResponse = {
      provider: 'Google Gemini',
      configured: true,
      model: 'gemini-3.5-flash',
      connectionStatus: 'CONFIGURED_NOT_TESTED',
      maskedKey: 'AQ.Ab...6WQ',
      message: 'Configured'
    };

    service.getAiStatus().subscribe((status) => {
      expect(status.configured).toBe(true);
      expect(status.model).toBe('gemini-3.5-flash');
      expect(status.provider).toBe('Google Gemini');
    });

    const statusReq = httpTestingController.expectOne(`${apiService.apiBaseUrl}/ai/status`);
    expect(statusReq.request.method).toBe('GET');
    statusReq.flush(mockStatus);
  });

  it('should validate connection to Gemini', () => {
    const mockStatus: AiStatusResponse = {
      provider: 'Google Gemini',
      configured: true,
      model: 'gemini-3.5-flash',
      connectionStatus: 'CONFIGURED_VERIFIED',
      maskedKey: 'AQ.Ab...6WQ',
      message: 'Connection verified successfully.'
    };

    service.validateConnection().subscribe((res) => {
      expect(res.connectionStatus).toBe('CONFIGURED_VERIFIED');
    });

    const valReq = httpTestingController.expectOne(`${apiService.apiBaseUrl}/ai/validate-connection`);
    expect(valReq.request.method).toBe('POST');
    valReq.flush(mockStatus);
  });

  it('should send generate request to Gemini', () => {
    const request: AiRequest = {
      prompt: 'Suggest 3 interview questions',
      taskType: 'INTERVIEW_PREP'
    };

    const mockResponse: AiResponse = {
      generatedText: '1. What is Java memory model? 2. Explain garbage collection. 3. What are virtual threads?',
      provider: 'Google Gemini',
      model: 'gemini-3.5-flash',
      executionTimeMs: 420,
      promptTokens: 15,
      completionTokens: 25,
      totalTokens: 40,
      finishReason: 'STOP',
      createdAt: '2026-10-31T12:00:00Z'
    };

    service.generate(request).subscribe((resp) => {
      expect(resp.generatedText).toContain('Java memory model');
      expect(resp.model).toBe('gemini-3.5-flash');
      expect(resp.totalTokens).toBe(40);
    });

    const genReq = httpTestingController.expectOne(`${apiService.apiBaseUrl}/ai/generate`);
    expect(genReq.request.method).toBe('POST');
    expect(genReq.request.body.prompt).toBe('Suggest 3 interview questions');
    genReq.flush(mockResponse);
  });
});
