import type { ParsedResume } from './api/resumes';
import { addSkill, emptyDraft, firstProblem, fromDraft, toDraft } from './resumeForm';
import type { Draft } from './resumeForm';

const data: ParsedResume = {
  education: { college: 'Sample Engineering College', degree: 'B.Tech', graduationYear: 2027 },
  skills: ['Java', 'MySQL'],
  projects: [{ name: 'Online Shopping', description: 'A store.', technologies: ['Java', 'MySQL'] }],
  experience: ['Summer intern', 'Hackathon winner'],
  lowConfidence: ['projects'],
};

function complete(): Draft {
  return toDraft(data);
}

describe('toDraft and fromDraft', () => {
  it('turn a resume into form text and back, with no flags left', () => {
    const draft = toDraft(data);
    expect(draft.graduationYear).toBe('2027');
    expect(draft.projects[0]?.technologies).toBe('Java, MySQL');
    expect(draft.experience).toBe('Summer intern\nHackathon winner');
    expect(fromDraft(draft)).toEqual({ ...data, lowConfidence: [] });
  });

  it('shows an empty year as an empty box', () => {
    expect(toDraft({ ...data, education: { ...data.education, graduationYear: null } }).graduationYear).toBe('');
  });

  it('trims text, splits technologies and experience, and drops projects without a name', () => {
    const draft: Draft = {
      ...emptyDraft(),
      college: '  C ',
      degree: ' D ',
      graduationYear: ' 2027 ',
      skills: [' Java ', ''],
      projects: [
        { name: ' Shop ', description: ' d ', technologies: 'Java, MySQL\nReact,, ' },
        { name: '  ', description: 'orphan', technologies: '' },
      ],
      experience: ' one \n\n two ',
    };
    expect(fromDraft(draft)).toEqual({
      education: { college: 'C', degree: 'D', graduationYear: 2027 },
      skills: ['Java'],
      projects: [{ name: 'Shop', description: 'd', technologies: ['Java', 'MySQL', 'React'] }],
      experience: ['one', 'two'],
      lowConfidence: [],
    });
  });

  it('sends no year when the box does not hold four digits', () => {
    expect(fromDraft({ ...complete(), graduationYear: '20x7' }).education.graduationYear).toBeNull();
    expect(fromDraft({ ...complete(), graduationYear: '' }).education.graduationYear).toBeNull();
  });
});

describe('firstProblem', () => {
  it('is null for a complete resume', () => {
    expect(firstProblem(complete())).toBeNull();
  });

  it('asks for the college, the degree and a skill, in that order', () => {
    expect(firstProblem(emptyDraft())?.message).toBe('Enter your college.');
    expect(firstProblem({ ...emptyDraft(), college: 'C' })?.message).toBe('Enter your degree.');
    expect(firstProblem({ ...emptyDraft(), college: 'C', degree: 'D' })?.message).toBe('Add at least one skill.');
  });

  it('accepts an empty year but not a wrong one', () => {
    expect(firstProblem({ ...complete(), graduationYear: '' })).toBeNull();
    expect(firstProblem({ ...complete(), graduationYear: '1800' })?.field).toBe('education.graduationYear');
    expect(firstProblem({ ...complete(), graduationYear: '20x7' })?.field).toBe('education.graduationYear');
    expect(firstProblem({ ...complete(), graduationYear: '2101' })?.field).toBe('education.graduationYear');
  });

  it('asks for a name when a project has details but no name', () => {
    const draft = { ...complete(), projects: [{ name: '', description: 'something', technologies: '' }] };
    expect(firstProblem(draft)?.message).toBe('Give each project a name.');
  });

  it('does not mind an empty project row', () => {
    const draft = { ...complete(), projects: [{ name: '', description: '', technologies: '' }] };
    expect(firstProblem(draft)).toBeNull();
  });
});

describe('addSkill', () => {
  it('adds a trimmed skill', () => {
    expect(addSkill(['Java'], '  Spring   Boot ')).toEqual(['Java', 'Spring Boot']);
  });

  it('ignores blanks and duplicates, whatever the case', () => {
    expect(addSkill(['Java'], '   ')).toEqual(['Java']);
    expect(addSkill(['Java'], 'java')).toEqual(['Java']);
  });

  it('stops at 30 skills', () => {
    const full = Array.from({ length: 30 }, (_, i) => `Skill${i}`);
    expect(addSkill(full, 'One more')).toBe(full);
  });
});