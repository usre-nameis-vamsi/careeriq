import { Routes } from '@angular/router';
import { LandingPageComponent } from './pages/landing/landing.component';
import { DashboardComponent } from './pages/dashboard/dashboard.component';
import { ResumesComponent } from './pages/resumes/resumes.component';
import { JobsComponent } from './pages/jobs/jobs.component';
import { MatchAnalysisComponent } from './pages/match-analysis/match-analysis.component';
import { ApplicationsComponent } from './pages/applications/applications.component';
import { InterviewPrepComponent } from './pages/interview-prep/interview-prep.component';
import { SettingsComponent } from './pages/settings/settings.component';
import { ProfileComponent } from './pages/profile/profile.component';
import { PersonalizationComponent } from './pages/personalization/personalization.component';
import { OAuthCallbackComponent } from './pages/auth/oauth-callback/oauth-callback.component';
import { authGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  { path: '', component: LandingPageComponent, title: 'CareerIQ — Precision Career Intelligence' },
  { path: 'welcome', component: LandingPageComponent, title: 'CareerIQ — Precision Career Intelligence' },
  { path: 'auth/callback', component: OAuthCallbackComponent, title: 'Authenticating — CareerIQ' },
  { path: 'dashboard', component: DashboardComponent, canActivate: [authGuard], title: 'CareerIQ — Executive Dashboard' },
  { path: 'resumes', component: ResumesComponent, canActivate: [authGuard], title: 'Resume Management — CareerIQ' },
  { path: 'jobs', component: JobsComponent, canActivate: [authGuard], title: 'Job Opportunities — CareerIQ' },
  { path: 'match-analysis', component: MatchAnalysisComponent, canActivate: [authGuard], title: 'ATS Match Analysis — CareerIQ' },
  { path: 'applications', component: ApplicationsComponent, canActivate: [authGuard], title: 'Application Tracker — CareerIQ' },
  { path: 'interview-prep', component: InterviewPrepComponent, canActivate: [authGuard], title: 'Technical Interview Preparation — CareerIQ' },
  { path: 'profile', component: ProfileComponent, canActivate: [authGuard], title: 'Candidate Profile — CareerIQ' },
  { path: 'personalization', component: PersonalizationComponent, canActivate: [authGuard], title: 'Personalization & Themes — CareerIQ' },
  { path: 'settings', component: SettingsComponent, canActivate: [authGuard], title: 'Account Settings — CareerIQ' },
  { path: '**', redirectTo: '' }
];
