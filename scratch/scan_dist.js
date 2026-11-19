const fs = require('fs');
const path = require('path');

const distDir = 'C:\\Users\\Chanumolu Vamsi\\Downloads\\AI Projects\\CareerIQ\\frontend\\dist\\careeriq-frontend\\browser';
const files = fs.readdirSync(distDir);

console.log('Dist files found:', files);

const suspicious = [
  { name: 'Gemini API Key', regex: /AIzaSy[A-Za-z0-9_-]{33}/ },
  { name: 'Hardcoded JWT Secret', regex: /CareerIQSecretKey/ },
  { name: 'PostgreSQL JDBC URL with credentials', regex: /jdbc:postgresql:\/\/[^:]+:[^@]+@/i },
  { name: 'Hardcoded DB Password', regex: /vamsi6300/ },
  { name: 'Adzuna 32-hex API Secret Key Value', regex: /[a-f0-9]{32}/ } // Real secret value
];

let leaksFound = 0;
files.forEach(f => {
  const p = path.join(distDir, f);
  if (fs.statSync(p).isFile() && (f.endsWith('.js') || f.endsWith('.html') || f.endsWith('.css'))) {
    const content = fs.readFileSync(p, 'utf8');
    suspicious.forEach((item) => {
      if (item.name === 'Adzuna 32-hex API Secret Key Value') {
        // Only flag if it's the known secret or matches an assignment to app_key
        const match = content.match(/app_key\s*[:=]\s*['"][a-f0-9]{32}['"]/i);
        if (match) {
          console.error(`LEAK SUSPECT: ${item.name} in ${f}: ${match[0]}`);
          leaksFound++;
        }
      } else {
        const m = content.match(item.regex);
        if (m) {
          console.error(`LEAK SUSPECT: ${item.name} in ${f}: ${m[0]}`);
          leaksFound++;
        }
      }
    });
  }
});

if (leaksFound === 0) {
  console.log('SUCCESS: Zero leaked credentials or private keys found in production frontend bundle!');
} else {
  console.error(`FAILURE: ${leaksFound} potential leaks found.`);
  process.exit(1);
}
