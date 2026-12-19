import { AlertTriangle, Briefcase, GitBranch, GraduationCap, Plus, Trash2, X, Zap } from 'lucide-react';
import { useId, useState } from 'react';
import type { KeyboardEvent, ReactNode } from 'react';
import { MAX_SKILLS, addSkill } from '../../lib/resumeForm';
import type { Draft, ProjectDraft } from '../../lib/resumeForm';
import { suggestSkills } from '../../lib/skillSuggestions';
import { Button } from '../ui/Button';
import { TextField } from '../ui/TextField';

interface Props {
  draft: Draft;
  onChange: (draft: Draft) => void;
  /** Fields the AI was unsure about or left empty. */
  flags: string[];
}

export function ReviewForm({ draft, onChange, flags }: Props) {
  const set = (patch: Partial<Draft>) => onChange({ ...draft, ...patch });
  const flagged = (prefix: string) => flags.some((f) => f === prefix || f.startsWith(`${prefix}.`));

  function updateProject(index: number, patch: Partial<ProjectDraft>) {
    set({ projects: draft.projects.map((p, i) => (i === index ? { ...p, ...patch } : p)) });
  }

  return (
    <div className="space-y-6">
      <Section icon={<GraduationCap className="size-4" aria-hidden />} title="Education" flagged={flagged('education')}>
        <TextField
          id="college"
          label="College"
          value={draft.college}
          maxLength={120}
          onChange={(e) => set({ college: e.target.value })}
        />
        <div className="mt-5 grid gap-5 sm:grid-cols-[1fr_180px]">
          <TextField
            id="degree"
            label="Degree"
            value={draft.degree}
            maxLength={120}
            onChange={(e) => set({ degree: e.target.value })}
          />
          <TextField
            id="graduationYear"
            label="Graduation year"
            inputMode="numeric"
            maxLength={4}
            value={draft.graduationYear}
            onChange={(e) => set({ graduationYear: e.target.value })}
          />
        </div>
      </Section>

      <Section icon={<Zap className="size-4" aria-hidden />} title="Skills" flagged={flagged('skills')}>
        <SkillsEditor skills={draft.skills} onChange={(skills) => set({ skills })} />
      </Section>

      <Section icon={<GitBranch className="size-4" aria-hidden />} title="Projects" flagged={flagged('projects')}>
        {draft.projects.length === 0 && (
          <p className="text-sm text-ink-secondary">No projects found. Add one if you have one.</p>
        )}
        <div className="space-y-5">
          {draft.projects.map((project, i) => (
            <div key={i} className="rounded-lg border border-line bg-surface-raised p-4">
              <TextField
                id={`project-${i}-name`}
                label="Project name"
                value={project.name}
                maxLength={100}
                onChange={(e) => updateProject(i, { name: e.target.value })}
              />
              <TextArea
                id={`project-${i}-description`}
                label="Description"
                value={project.description}
                rows={3}
                maxLength={600}
                onChange={(description) => updateProject(i, { description })}
                className="mt-5"
              />
              <TextField
                id={`project-${i}-technologies`}
                label="Technologies"
                helper="Separate with commas."
                value={project.technologies}
                onChange={(e) => updateProject(i, { technologies: e.target.value })}
                className="mt-5"
              />
              <Button
                variant="ghost"
                size="sm"
                className="mt-4"
                aria-label={`Remove project ${i + 1}`}
                icon={<Trash2 className="size-3.5" aria-hidden />}
                onClick={() => set({ projects: draft.projects.filter((_, idx) => idx !== i) })}
              >
                Remove project
              </Button>
            </div>
          ))}
        </div>
        {draft.projects.length < 8 && (
          <Button
            variant="secondary"
            className="mt-5"
            icon={<Plus className="size-4" aria-hidden />}
            onClick={() => set({ projects: [...draft.projects, { name: '', description: '', technologies: '' }] })}
          >
            Add project
          </Button>
        )}
      </Section>

      <Section icon={<Briefcase className="size-4" aria-hidden />} title="Experience" flagged={flagged('experience')}>
        <TextArea
          id="experience"
          label="Experience (one entry per line)"
          value={draft.experience}
          rows={3}
          maxLength={1800}
          onChange={(experience) => set({ experience })}
        />
      </Section>
    </div>
  );
}

function Section({ icon, title, flagged, children }: { icon: ReactNode; title: string; flagged: boolean; children: ReactNode }) {
  return (
    <section className="rounded-xl border border-line bg-surface p-6">
      <div className="flex items-center justify-between gap-3">
        <h2 className="flex items-center gap-3 text-lg font-semibold tracking-heading">
          <span className="grid size-9 place-items-center rounded-sm bg-primary/10 text-primary">{icon}</span>
          {title}
        </h2>
        {flagged && (
          <span className="inline-flex items-center gap-1.5 rounded-full border border-warning/40 bg-warning/10 px-3 py-1 text-xs font-semibold text-warning">
            <AlertTriangle className="size-3.5" aria-hidden />
            Please check
          </span>
        )}
      </div>
      <div className="mt-5">{children}</div>
    </section>
  );
}

/** The skills box. While the student types it suggests skills, like the topic box on GitHub. */
function SkillsEditor({ skills, onChange }: { skills: string[]; onChange: (skills: string[]) => void }) {
  const [input, setInput] = useState('');
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const listId = useId();

  const options = open && skills.length < MAX_SKILLS ? suggestSkills(input, skills) : [];
  const expanded = options.length > 0;

  function pick(text: string) {
    onChange(addSkill(skills, text));
    setInput('');
    setOpen(false);
    setActive(-1);
  }

  function onKeyDown(e: KeyboardEvent<HTMLInputElement>) {
    if (e.key === 'ArrowDown' && expanded) {
      e.preventDefault();
      setActive((a) => (a + 1) % options.length);
    } else if (e.key === 'ArrowUp' && expanded) {
      e.preventDefault();
      setActive((a) => (a <= 0 ? options.length - 1 : a - 1));
    } else if (e.key === 'Escape' && expanded) {
      e.preventDefault();
      setOpen(false);
      setActive(-1);
    } else if (e.key === 'Enter') {
      e.preventDefault();
      pick(expanded && options[active] ? options[active] : input);
    }
  }

  return (
    <div>
      {skills.length > 0 && (
        <ul className="flex flex-wrap gap-2">
          {skills.map((skill) => (
            <li
              key={skill}
              className="inline-flex items-center gap-1.5 rounded-full border border-primary/40 bg-primary/5 py-1 pl-3.5 pr-1.5 text-sm font-medium text-primary"
            >
              {skill}
              <button
                type="button"
                aria-label={`Remove ${skill}`}
                onClick={() => onChange(skills.filter((s) => s !== skill))}
                className="grid size-5 place-items-center rounded-full transition-colors hover:bg-primary/20"
              >
                <X className="size-3" aria-hidden />
              </button>
            </li>
          ))}
        </ul>
      )}
      <div className="mt-4 flex gap-3">
        <div className="relative min-w-0 flex-1">
          <input
            role="combobox"
            aria-label="Add a skill"
            aria-autocomplete="list"
            aria-expanded={expanded}
            aria-controls={expanded ? listId : undefined}
            aria-activedescendant={expanded && active >= 0 ? `${listId}-${active}` : undefined}
            autoComplete="off"
            placeholder="Add a skill, for example Java"
            value={input}
            maxLength={40}
            onChange={(e) => {
              setInput(e.target.value);
              setOpen(true);
              setActive(-1);
            }}
            onKeyDown={onKeyDown}
            onBlur={() => {
              setOpen(false);
              setActive(-1);
            }}
            className="h-10 w-full rounded-md border border-line-strong bg-surface-raised px-4 text-[15px] text-ink outline-none focus:border-primary"
          />
          {expanded && (
            <ul
              id={listId}
              role="listbox"
              aria-label="Skill suggestions"
              className="absolute left-0 right-0 top-full z-20 mt-1 max-h-60 overflow-auto rounded-md border border-line-strong bg-surface-raised py-1 shadow-glow"
            >
              {options.map((name, i) => (
                <li
                  key={name}
                  id={`${listId}-${i}`}
                  role="option"
                  aria-selected={i === active}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => pick(name)}
                  className={`cursor-pointer px-4 py-2 text-sm ${
                    i === active ? 'bg-primary/10 text-primary' : 'text-ink hover:bg-primary/5'
                  }`}
                >
                  {name}
                </li>
              ))}
            </ul>
          )}
        </div>
        <Button variant="secondary" icon={<Plus className="size-4" aria-hidden />} onClick={() => pick(input)}>
          Add
        </Button>
      </div>
    </div>
  );
}

function TextArea({
  id,
  label,
  value,
  rows,
  maxLength,
  onChange,
  className = '',
}: {
  id: string;
  label: string;
  value: string;
  rows: number;
  maxLength: number;
  onChange: (value: string) => void;
  className?: string;
}) {
  return (
    <div className={className}>
      <label htmlFor={id} className="mb-2 block text-sm font-medium text-ink">
        {label}
      </label>
      <textarea
        id={id}
        rows={rows}
        maxLength={maxLength}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className="w-full rounded-md border border-line-strong bg-surface-raised p-4 text-[15px] text-ink outline-none focus:border-primary"
      />
    </div>
  );
}