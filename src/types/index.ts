export type CandidateStatus =
  | 'Applied'
  | 'Shortlisted'
  | 'Assessment Pending'
  | 'Interview Scheduled'
  | 'Selected'
  | 'Rejected'
  | 'On Hold';

export interface Candidate {
  id: string;
  name: string;
  email: string;
  avatar: string;
  role: string;
  experienceYears: number;
  location: string;
  skills: string[];
  status: CandidateStatus;
  matchScore: number;
  hasResume: boolean;
  resumeFileName?: string;
  appliedDate: string;
  appliedJobId: string;
  appliedJobTitle: string;
  phone: string;
  githubUrl?: string;
  linkedinUrl?: string;
  summary: string;
  assessmentScore?: number;
}

export type JobStatus = 'Active' | 'Paused' | 'Closed' | 'Draft';
export type EmploymentType = 'Full-time' | 'Part-time' | 'Contract' | 'Internship';

export interface Job {
  id: string;
  title: string;
  department: string;
  location: string;
  employmentType: EmploymentType;
  experienceRequired: string;
  salaryRange: string;
  requiredSkills: string[];
  deadline: string;
  applicantsCount: number;
  shortlistedCount: number;
  status: JobStatus;
  description: string;
  postedDate: string;
}

export type Difficulty = 'Easy' | 'Medium' | 'Hard';
export type ProgrammingLanguage = 'TypeScript' | 'Python' | 'Java' | 'C++' | 'Go';

export interface CodingProblem {
  id: string;
  title: string;
  difficulty: Difficulty;
  category: string;
  acceptanceRate: number;
  totalSubmissions: number;
  description: string;
  examples: { input: string; output: string; explanation?: string }[];
  constraints: string[];
  starterCode: Record<ProgrammingLanguage, string>;
  testCases: { id: string; input: string; expectedOutput: string; isHidden?: boolean }[];
}

export interface CodingSubmission {
  id: string;
  candidateId: string;
  candidateName: string;
  problemId: string;
  problemTitle: string;
  language: ProgrammingLanguage;
  submittedAt: string;
  status: 'Passed' | 'Failed';
  testCasesPassed: number;
  totalTestCases: number;
  executionTimeMs: number;
  memoryMb: number;
  sourceCode: string;
}

export type InterviewType = 'Technical' | 'HR' | 'System Design' | 'Managerial';
export type InterviewStatus = 'Scheduled' | 'In Progress' | 'Completed' | 'Cancelled';

export interface Interview {
  id: string;
  candidateId: string;
  candidateName: string;
  candidateRole: string;
  interviewerName: string;
  interviewerRole: string;
  type: InterviewType;
  round: string;
  date: string;
  time: string;
  durationMinutes: number;
  status: InterviewStatus;
  meetingLink: string;
}

export type Recommendation = 'Strong Hire' | 'Hire' | 'Hold' | 'Reject';

export interface InterviewFeedback {
  id: string;
  interviewId: string;
  candidateName: string;
  role: string;
  interviewerName: string;
  date: string;
  technicalKnowledge: number;
  problemSolving: number;
  communication: number;
  codingPerformance: number;
  overallScore: number;
  recommendation: Recommendation;
  comments: string;
}

export interface NotificationItem {
  id: string;
  title: string;
  description: string;
  time: string;
  read: boolean;
  type: 'info' | 'success' | 'warning';
}
