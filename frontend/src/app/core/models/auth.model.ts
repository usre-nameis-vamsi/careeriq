export interface UserDto {
  id: number;
  username?: string;
  email: string;
  fullName?: string;
  mobileNumber?: string;
  role?: string;
  createdAt?: string;
}

export interface AuthResponse {
  token: string;
  tokenType?: string;
  user?: UserDto;
  username?: string;
  email?: string;
  fullName?: string;
}

export interface LoginRequest {
  email?: string;
  identifier?: string;
  usernameOrEmail?: string;
  password: string;
  rememberMe?: boolean;
}

export interface RegisterRequest {
  fullName: string;
  email: string;
  mobileNumber?: string;
  password: string;
  confirmPassword?: string;
  username?: string;
}

export interface ProfileUpdateRequest {
  fullName: string;
  email: string;
  mobileNumber?: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
  confirmPassword?: string;
}

export interface ForgotPasswordRequest {
  identifier: string;
}

export interface ResetPasswordRequest {
  token: string;
  newPassword: string;
  confirmPassword?: string;
}

export interface OtpVerificationRequest {
  identifier: string;
  otp: string;
}

export interface OtpRequestResponse {
  status: string;
  message: string;
  destination?: string;
  deliveryMethod?: string;
  cooldownSeconds?: number;
  expirationMinutes?: number;
}

export interface OtpResetPasswordRequest {
  resetToken: string;
  newPassword: string;
  confirmPassword?: string;
}

export interface OAuthProviderStatus {
  enabled: boolean;
  configured: boolean;
}

export interface OAuthStatusResponse {
  google: OAuthProviderStatus;
  github: OAuthProviderStatus;
}

export interface OAuthUrlResponse {
  configured?: boolean;
  authorizationUrl: string | null;
  provider: string;
  state?: string;
  message?: string;
}

export interface OAuthExchangeRequest {
  code: string;
  state: string;
  provider?: string;
}

export interface UserProfileFull {
  id: number;
  email: string;
  fullName: string;
  mobileNumber?: string;
  role?: string;
  createdAt?: string;

  headline?: string;
  bio?: string;
  currentJobRole?: string;
  targetRole?: string;
  yearsOfExperience?: number;
  skills?: string;

  linkedinUrl?: string;
  githubUrl?: string;
  portfolioUrl?: string;
  websiteUrl?: string;

  resumesCount: number;
  savedJobsCount: number;
  applicationsCount: number;
  matchAnalysesCount: number;
  completedSubsectionsCount: number;
  totalQuizzesAttempted: number;

  interviewProgressPercentage: number;
  averageQuizScore: number;
  bestQuizScore: number;
}

export interface UserProfileFullUpdateRequest {
  fullName?: string;
  mobileNumber?: string;
  headline?: string;
  bio?: string;
  currentJobRole?: string;
  targetRole?: string;
  yearsOfExperience?: number;
  skills?: string;
  linkedinUrl?: string;
  githubUrl?: string;
  portfolioUrl?: string;
  websiteUrl?: string;
}

export interface UserPreferences {
  theme: 'DARK' | 'LIGHT' | 'SYSTEM' | string;
  accentColor?: string;
  fontSize?: 'SMALL' | 'MEDIUM' | 'LARGE' | string;
  sidebarCollapsed?: boolean;
  reducedMotion?: boolean;
  highContrast?: boolean;
}
