import type { ParsedResume } from './api/resumes';

export const YEAR_MIN = 1990;
export const YEAR_MAX = 2100;
export const MAX_SKILLS = 30;

export interface ProjectDraft {
  name: string;
  description: string;
  /** Comma separated, as typed. */
  technologies: string;
}

/** The form's own shape: everything is plain text the student can edit. */
export interface Draft {
  college: string;
  degree: string;
  graduationYear: string;
  skills: string[];
  projects: ProjectDraft[];
  /** One entry per line. */
  experience: string;
}

export interface Problem {
  field: string;
  message: string;
}

export function emptyDraft(): Draft {
  return { college: '', degree: '', graduationYear: '', skills: [], projects: [], experience: '' };
}

export function toDraft(data: ParsedResume): Draft {
  return {
    college: data.education.college,
    degree: data.education.degree,
    graduationYear: data.education.graduationYear === null ? '' : String(data.education.graduationYear),
    skills: [...data.skills],
    projects: data.projects.map((p) => ({
      name: p.name,
      description: p.description,
      technologies: p.technologies.join(', '),
    })),
    experience: data.experience.join('\n'),
  };
}

function splitList(text: string, separator: RegExp): string[] {
  return text
    .split(separator)
    .map((s) => s.trim())
    .filter(Boolean);
}

/** What is sent to the server. Nothing stays flagged once the student has looked at it. */
export function fromDraft(draft: Draft): ParsedResume {
  const year = draft.graduationYear.trim();
  return {
    education: {
      college: draft.college.trim(),
      degree: draft.degree.trim(),
      graduationYear: /^\d{4}$/.test(year) ? Number(year) : null,
    },
    skills: draft.skills.map((s) => s.trim()).filter(Boolean),
    projects: draft.projects
      .filter((p) => p.name.trim())
      .map((p) => ({
        name: p.name.trim(),
        description: p.description.trim(),
        technologies: splitList(p.technologies, /[,\n]/),
      })),
    experience: splitList(draft.experience, /\n/),
    lowConfidence: [],
  };
}

/** The first thing that stops the resume from being confirmed. Same rules and wording as the server. */
export function firstProblem(draft: Draft): Problem | null {
  if (!draft.college.trim()) return { field: 'education.college', message: 'Enter your college.' };
  if (!draft.degree.trim()) return { field: 'education.degree', message: 'Enter your degree.' };
  const year = draft.graduationYear.trim();
  if (year && !(/^\d{4}$/.test(year) && Number(year) >= YEAR_MIN && Number(year) <= YEAR_MAX)) {
    return { field: 'education.graduationYear', message: `Enter a graduation year between ${YEAR_MIN} and ${YEAR_MAX}.` };
  }
  if (!draft.skills.some((s) => s.trim())) return { field: 'skills', message: 'Add at least one skill.' };
  if (draft.projects.some((p) => !p.name.trim() && (p.description.trim() || p.technologies.trim()))) {
    return { field: 'projects', message: 'Give each project a name.' };
  }
  return null;
}

/** Adds a skill unless it is blank, a duplicate, or the list is full. */
export function addSkill(skills: string[], input: string): string[] {
  const skill = input.trim().replace(/\s+/g, ' ').slice(0, 40);
  if (!skill || skills.length >= MAX_SKILLS) return skills;
  if (skills.some((s) => s.toLowerCase() === skill.toLowerCase())) return skills;
  return [...skills, skill];
}