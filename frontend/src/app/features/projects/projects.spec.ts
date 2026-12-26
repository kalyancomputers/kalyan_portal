import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Type, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { ProjectPage } from './project-page';
import { Project, STAGE_NAMES, Stage } from './project.models';
import { ProjectsPage } from './projects-page';

const PROJECT: Project = {
  id: 1,
  code: 'KC-2026-001',
  name: 'Anklav road',
  place: {
    divisionId: 1,
    division: 'Anand',
    subDivisionId: 1,
    subDivision: 'Borsad',
    talukaId: 1,
    taluka: 'Anklav',
  },
  engineerId: 2,
  engineer: 'Jignesh',
  status: 'ALLOTTED',
  archived: false,
  stages: (Object.keys(STAGE_NAMES) as Stage[]).map((stage, index) => ({
    stage,
    doneOn: index === 0 ? '2026-12-01' : null,
    days: index === 1 ? 5 : null,
    expectedDays: index === 0 ? null : 15,
  })),
  stagesDone: 1,
  nextStage: 'SURVEY',
  canSubmitNext: true,
  canDelete: false,
  delayedByDays: 0,
  totalDays: 5,
};

async function textOf(page: Type<unknown>, role: string, url: string, answer: object) {
  TestBed.resetTestingModule();
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      provideRouter([]),
      { provide: AuthService, useValue: { user: signal({ role }) } },
      {
        provide: ActivatedRoute,
        useValue: { snapshot: { paramMap: convertToParamMap({ id: '1' }) } },
      },
    ],
  });
  const fixture = TestBed.createComponent(page);
  const server = TestBed.inject(HttpTestingController);
  (await vi.waitFor(() => server.expectOne(url))).flush(answer);
  const element = fixture.nativeElement as HTMLElement;
  await vi.waitFor(() => expect(element.textContent).toContain('Anklav road'));
  return element.textContent;
}

describe('projects', () => {
  it('lets engineers only submit the next stage', async () => {
    const engineerList = await textOf(ProjectsPage, 'ENGINEER', '/api/projects', [PROJECT]);
    expect(engineerList).toContain('Anklav road');
    expect(engineerList).not.toMatch(/Create project|Edit|Archive|Show archived/);
    const engineerPage = await textOf(ProjectPage, 'ENGINEER', '/api/projects/1', PROJECT);
    expect(engineerPage).toContain('Submit');
    expect(engineerPage).not.toContain('Admin correction');

    expect(await textOf(ProjectsPage, 'ADMIN', '/api/projects', [PROJECT])).toMatch(
      /Create project[^]*Edit[^]*Archive/,
    );
    expect(await textOf(ProjectPage, 'ADMIN', '/api/projects/1', PROJECT)).toContain(
      'Admin correction',
    );
  });

  it('lets only the admin upload the TS order', async () => {
    const waiting: Project = { ...PROJECT, nextStage: 'TS_ORDER', canSubmitNext: false };
    expect(await textOf(ProjectPage, 'ADMIN', '/api/projects/1', waiting)).toContain(
      'TS order PDF',
    );
    expect(await textOf(ProjectPage, 'ENGINEER', '/api/projects/1', waiting)).not.toMatch(
      /TS order PDF|Choose file/,
    );
  });
});
