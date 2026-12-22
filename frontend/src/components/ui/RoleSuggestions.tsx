const ROLES = [
  'Backend developer',
  'Frontend developer',
  'Full stack developer',
  'Software engineer',
  'Java developer',
  'Python developer',
  'JavaScript developer',
  'C developer',
  'C++ developer',
  '.NET developer',
  'Web developer',
  'Mobile app developer',
  'Android developer',
  'Data analyst',
  'Data scientist',
  'Machine learning engineer',
  'DevOps engineer',
  'Cloud engineer',
  'QA / test engineer',
  'Cybersecurity analyst',
];

/** Role suggestions for any input that has list="target-role-options". Typing a different role still works. */
export function RoleSuggestions() {
  return (
    <datalist id="target-role-options">
      {ROLES.map((r) => (
        <option key={r} value={r} />
      ))}
    </datalist>
  );
}