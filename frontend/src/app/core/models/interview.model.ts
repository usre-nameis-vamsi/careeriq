export interface QuestionDto {
  id: number;
  category: string;
  difficulty: 'Entry' | 'Mid' | 'Senior' | 'Staff';
  question: string;
  answerSummary: string;
  keyPoints: string[];
  bookmarked: boolean;
  completed: boolean;
  targetRole?: string;
  expanded?: boolean;
}

export interface InterviewProgressDto {
  totalQuestions: number;
  completedQuestions: number;
  bookmarkedQuestions: number;
  completionPercentage: number;
  categoryProgress: { [category: string]: number };
}

export interface SubsectionOverview {
  id: string;
  title: string;
  category: string;
  orderIndex: number;
  learningCompleted: boolean;
  quizCompleted: boolean;
  fullyCompleted: boolean;
  bestQuizScore?: number;
  attemptsCount: number;
}

export interface LearningContent {
  subsectionId: string;
  title: string;
  category: string;
  difficulty: string;
  introduction: string;
  detailedExplanation: string;
  keyConcepts: string[];
  practicalExamples?: string;
  practicalImplementation?: string;
  codeSnippet?: string;
  realWorldApplications?: string[];
  realWorldUseCases?: string[];
  commonInterviewQuestions?: string[];
  interviewQuestions?: string[];
  importantMistakes?: string[];
  commonPitfalls?: string[];
  keyTakeaways: string[];
  learningCompleted: boolean;
  quizCompleted: boolean;
  bestQuizScore: number;
  attemptsCount: number;
  remainingAttempts: number;
}

export interface QuizQuestion {
  index: number;
  questionText: string;
  optionA: string;
  optionB: string;
  optionC: string;
  optionD: string;
  selectedOption?: string;
}

export interface StartQuizResponse {
  attemptId: number;
  category: string;
  subsectionId: string;
  subsectionTitle: string;
  difficulty: string;
  attemptNumber: number;
  totalQuestions: number;
  timeLimitSeconds: number;
  remainingAttempts: number;
  maxAttempts?: number;
  questions: QuizQuestion[];
}

export interface QuizQuestionResult {
  index: number;
  questionText: string;
  optionA: string;
  optionB: string;
  optionC: string;
  optionD: string;
  selectedOption: string;
  correctOption: string;
  isCorrect: boolean;
  correct?: boolean;
  explanation: string;
}

export interface QuizResult {
  attemptId: number;
  category: string;
  subsectionId: string;
  subsectionTitle: string;
  difficulty: string;
  attemptNumber: number;
  totalQuestions: number;
  correctAnswers: number;
  correctAnswersCount?: number;
  scorePercentage: number;
  passed: boolean;
  timeSpentSeconds: number;
  status: string;
  startedAt?: string;
  submittedAt?: string;
  completedAt?: string;
  remainingAttempts: number;
  attemptsRemaining?: number;
  maxAttempts?: number;
  canReattempt?: boolean;
  bestScore?: number;
  isSubsectionFullyCompleted?: boolean;
  questions: QuizQuestionResult[];
}

export interface CategoryProgress {
  category: string;
  totalSubsections: number;
  completedSubsections: number;
  completionPercentage: number;
  quizAttemptsCount: number;
  bestScore: number;
}

export interface CurriculumProgressSummary {
  overallCompletionPercentage: number;
  totalSubsections: number;
  completedSubsections: number;
  totalQuizzesAttempted: number;
  totalQuizzesCompleted?: number;
  averageQuizScore: number;
  bestQuizScore: number;
  categories: { [category: string]: CategoryProgress };
  categoryProgress?: CategoryProgress[];
}
