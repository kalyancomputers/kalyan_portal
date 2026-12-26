export type Stage =
  'DATE_ALLOTTED' | 'SURVEY' | 'SOFT_COPY' | 'HARD_COPY' | 'TS_ORDER' | 'COURIER' | 'RECEIVED';

export type ProjectStatus =
  'PENDING' | 'ALLOTTED' | 'STARTED' | 'COMPLETED' | 'TS_UPLOADED' | 'COURIER' | 'RECEIVED';

export const STAGE_NAMES: Record<Stage, string> = {
  DATE_ALLOTTED: 'Date allotted',
  SURVEY: 'Survey',
  SOFT_COPY: 'Soft copy submitted',
  HARD_COPY: 'Hard copy submitted',
  TS_ORDER: 'TS order uploaded',
  COURIER: 'Sent by courier',
  RECEIVED: 'Received',
};

export const STATUS_NAMES: Record<ProjectStatus, string> = {
  PENDING: 'Pending',
  ALLOTTED: 'Allotted',
  STARTED: 'Started',
  COMPLETED: 'Completed',
  TS_UPLOADED: 'TS Uploaded',
  COURIER: 'Courier',
  RECEIVED: 'Received',
};

export interface ProjectStage {
  stage: Stage;
  /** Empty when not submitted yet. */
  doneOn: string | null;
  /** Taken, or so far for the next stage. */
  days: number | null;
  expectedDays: number | null;
}

export interface Project {
  id: number;
  code: string;
  name: string;
  place: {
    divisionId: number;
    division: string;
    subDivisionId: number;
    subDivision: string;
    talukaId: number;
    taluka: string;
  };
  engineerId: number | null;
  engineer: string | null;
  status: ProjectStatus;
  archived: boolean;
  /** Always all seven, in order. */
  stages: ProjectStage[];
  stagesDone: number;
  nextStage: Stage | null;
  canSubmitNext: boolean;
  /** Pending and without documents. Other projects are archived. */
  canDelete: boolean;
  delayedByDays: number;
  totalDays: number | null;
}

/** The engineer still has work to do. */
export function isOpen(project: Project): boolean {
  return !project.archived && (project.status === 'ALLOTTED' || project.status === 'STARTED');
}
