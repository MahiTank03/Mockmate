/**
 * Common skills for the suggestion list, most popular first. The student can still type any skill that is not here.
 */
export const SKILL_SUGGESTIONS: string[] = [
  // Languages
  'Java', 'JavaScript', 'Python', 'C', 'C++', 'C#', 'TypeScript', 'SQL', 'HTML', 'CSS', 'PHP', 'Kotlin', 'Swift',
  'Go', 'Rust', 'Ruby', 'R', 'Dart', 'Scala', 'MATLAB', 'Bash', 'PL/SQL', 'Perl', 'Assembly',
  // Front end
  'React', 'Angular', 'Vue.js', 'Next.js', 'Redux', 'Bootstrap', 'Tailwind CSS', 'jQuery', 'Sass', 'Material UI',
  'Vite', 'Webpack',
  // Back end
  'Node.js', 'Express.js', 'Spring Boot', 'Spring MVC', 'Spring Security', 'Hibernate', 'JPA', 'JDBC', 'Servlets',
  'JSP', 'Thymeleaf', 'Django', 'Flask', 'FastAPI', 'Laravel', 'ASP.NET', '.NET', 'REST APIs', 'GraphQL',
  'WebSockets', 'JWT', 'OAuth', 'Microservices', 'Maven', 'Gradle',
  // Databases
  'MySQL', 'PostgreSQL', 'MongoDB', 'SQLite', 'Oracle', 'SQL Server', 'Redis', 'Firebase', 'Cassandra', 'DynamoDB',
  'Elasticsearch', 'DBMS', 'NoSQL',
  // Tools and DevOps
  'Git', 'GitHub', 'GitLab', 'Docker', 'Kubernetes', 'Jenkins', 'GitHub Actions', 'CI/CD', 'Linux', 'Nginx',
  'Apache Tomcat', 'Postman', 'Swagger', 'Jira', 'VS Code', 'IntelliJ IDEA', 'Eclipse', 'Android Studio', 'Figma',
  'Kafka', 'RabbitMQ', 'Terraform', 'Ansible',
  // Cloud
  'AWS', 'Azure', 'Google Cloud', 'Heroku', 'Vercel', 'Netlify', 'Render',
  // Mobile
  'Android', 'Flutter', 'React Native', 'iOS', 'Jetpack Compose',
  // Data and AI
  'Machine Learning', 'Deep Learning', 'NLP', 'Pandas', 'NumPy', 'Scikit-learn', 'TensorFlow', 'PyTorch', 'OpenCV',
  'Power BI', 'Tableau', 'Excel', 'Data Analysis', 'Data Structures', 'Algorithms', 'Matplotlib', 'Jupyter',
  // Computer science
  'OOP', 'Operating Systems', 'Computer Networks', 'System Design', 'Design Patterns', 'Multithreading', 'Agile',
  'Scrum', 'Software Testing', 'Unit Testing', 'JUnit', 'Mockito', 'Selenium', 'Cypress', 'Jest', 'Compiler Design',
  'Computer Architecture',
  // Other
  'Cybersecurity', 'Ethical Hacking', 'Wireshark', 'Blockchain', 'Solidity', 'IoT', 'Arduino', 'Raspberry Pi', 'Unity',
  'Game Development', 'JavaFX', 'Swing', 'Three.js',
  // Office and design
  'MS Office', 'MS Excel', 'MS Word', 'Tally', 'Digital Marketing', 'SEO', 'Content Writing', 'Canva', 'Photoshop',
  'UI/UX Design',
];

/** "Node.js", "nodejs" and "NodeJS" all become "nodejs". */
const key = (text: string) => text.toLowerCase().replace(/[^a-z0-9+#]/g, '');

function startsAWord(name: string, q: string): boolean {
  return name
    .toLowerCase()
    .split(/[^a-z0-9+#]+/)
    .some((word) => word.startsWith(q));
}

/**
 * Skills to suggest for what the student has typed so far. Names that start with the text come first,
 * then names with a word that starts with it. Skills already on the list are left out.
 */
export function suggestSkills(query: string, have: string[], limit = 6): string[] {
  const q = key(query);
  if (!q) return [];
  const taken = new Set(have.map(key));
  const starts: string[] = [];
  const inside: string[] = [];
  for (const name of SKILL_SUGGESTIONS) {
    const k = key(name);
    if (taken.has(k)) continue;
    if (k.startsWith(q)) starts.push(name);
    else if (startsAWord(name, q) || (q.length >= 3 && k.includes(q))) inside.push(name);
  }
  return [...starts, ...inside].slice(0, limit);
}