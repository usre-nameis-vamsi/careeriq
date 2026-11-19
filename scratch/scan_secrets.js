const fs = require('fs');
const path = require('path');

const ROOT_DIR = 'C:\\Users\\Chanumolu Vamsi\\Downloads\\AI Projects\\CareerIQ';

const EXCLUDE_DIRS = new Set([
  'node_modules',
  'target',
  'dist',
  '.git',
  '.angular',
  '.idea',
  'chrome-profile'
]);

const SENSITIVE_PATTERNS = [
  { name: 'Gemini / Google API Key', regex: /AIzaSy[A-Za-z0-9_-]{33}/g },
  { name: 'JWT Secret Hardcoded', regex: /CareerIQSecretKey[A-Za-z0-9]+/g },
  { name: 'Generic Password Assignment', regex: /(?:password|passwd|pwd|secret|api[_-]?key|app[_-]?key)\s*[:=]\s*["']?([^"'#\s\n\r${}]{6,})["']?/gi },
  { name: 'Private Key Header', regex: /-----BEGIN\s+(?:RSA\s+)?PRIVATE\s+KEY-----/g },
  { name: 'JDBC URL with credentials', regex: /jdbc:postgresql:\/\/[^:]+:[^@]+@/gi },
  { name: 'Authorization Bearer Token', regex: /Bearer\s+[A-Za-z0-9-_=]+\.[A-Za-z0-9-_=]+\.[A-Za-z0-9-_.+/=]+/gi },
  { name: 'AWS Access Key', regex: /(?:A3T[A-Z0-9]|AKIA|AGPA|AIDA|AROA|AIPA|ANPA|ANVA|ASIA)[A-Z0-9]{16}/g },
  { name: 'GitHub Personal Access Token', regex: /gh[pousr]_[A-Za-z0-9_]{36,}/g }
];

const findings = [];

function scanFile(filePath) {
  const ext = path.extname(filePath).toLowerCase();
  const base = path.basename(filePath).toLowerCase();

  // Read text content
  let content = '';
  try {
    content = fs.readFileSync(filePath, 'utf8');
  } catch (e) {
    return; // binary or unreadable
  }

  const lines = content.split('\n');

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    const lineNum = i + 1;

    for (const pat of SENSITIVE_PATTERNS) {
      pat.regex.lastIndex = 0;
      let match;
      while ((match = pat.regex.exec(line)) !== null) {
        const matchedStr = match[0];
        const val = match[1] || matchedStr;

        // Skip placeholders
        if (
          val.includes('your_') ||
          val.includes('here') ||
          val.includes('placeholder') ||
          val.includes('EXAMPLE') ||
          val.includes('CHANGE_ME') ||
          val.startsWith('${') ||
          val.includes('${') ||
          val === 'postgres' ||
          val === 'password' ||
          val === 'string' ||
          val === 'boolean' ||
          val === 'undefined' ||
          val === 'null' ||
          val === 'false' ||
          val === 'true' ||
          val === 'validate' ||
          val.includes('BCrypt') ||
          val.includes('PasswordEncoder')
        ) {
          continue;
        }

        findings.push({
          file: path.relative(ROOT_DIR, filePath),
          line: lineNum,
          category: pat.name,
          preview: line.trim().substring(0, 60) + '...'
        });
      }
    }
  }
}

function traverse(dir) {
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  for (const entry of entries) {
    const fullPath = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      if (!EXCLUDE_DIRS.has(entry.name)) {
        traverse(fullPath);
      }
    } else {
      scanFile(fullPath);
    }
  }
}

console.log('Starting project-wide scan...');
traverse(ROOT_DIR);
console.log(`Scan complete. Found ${findings.length} potential findings.`);

// Group findings by file and category
const summary = {};
for (const f of findings) {
  const k = `${f.category} in ${f.file}`;
  if (!summary[k]) {
    summary[k] = { file: f.file, category: f.category, lines: [] };
  }
  summary[k].lines.push(f.line);
}

for (const k of Object.keys(summary)) {
  console.log(`- [${summary[k].category}] ${summary[k].file} (Lines: ${summary[k].lines.join(', ')})`);
}

fs.writeFileSync(
  path.join(ROOT_DIR, 'scratch', 'secret_scan_findings.json'),
  JSON.stringify(findings, null, 2)
);
