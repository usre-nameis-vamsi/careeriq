const http = require('http');
const fs = require('fs');
const path = require('path');

function request(method, reqPath, data = null, headers = {}) {
  return new Promise((resolve, reject) => {
    const defaultHeaders = {
      'Content-Type': 'application/json',
      'Connection': 'close',
      ...headers
    };
    if (data) {
      defaultHeaders['Content-Length'] = Buffer.byteLength(data);
    }
    const req = http.request({
      hostname: '127.0.0.1',
      port: 8080,
      path: reqPath,
      method,
      agent: false,
      headers: defaultHeaders
    }, (res) => {
      let body = '';
      res.on('data', chunk => body += chunk);
      res.on('end', () => {
        let parsed = null;
        try {
          parsed = body ? JSON.parse(body) : null;
        } catch (e) {
          parsed = body;
        }
        resolve({ status: res.statusCode, body: parsed });
      });
    });
    req.on('error', reject);
    if (data) {
      req.write(data);
    }
    req.end();
  });
}

async function runTests() {
  console.log('================================================================');
  console.log('   CAREERIQ PHASE 4.3.9 COMPREHENSIVE END-TO-END VERIFICATION');
  console.log('================================================================\n');

  let passedTests = 0;
  let totalTests = 0;

  function assert(condition, message) {
    totalTests++;
    if (condition) {
      console.log(`  [PASS] ${message}`);
      passedTests++;
    } else {
      console.error(`  [FAIL] ${message}`);
      throw new Error(`Assertion failed: ${message}`);
    }
  }

  // -------------------------------------------------------------------------
  // TEST GROUP 1: AUTHENTICATION & ERROR HANDLING (ITEM 7)
  // -------------------------------------------------------------------------
  console.log('--- TEST GROUP 1: AUTHENTICATION & LOGIN ERROR HANDLING ---');

  // 1.1 Bad Credentials Error Response
  const badLoginRes = await request('POST', '/api/auth/login', JSON.stringify({
    email: 'nonexistent_qa_user_999@careeriq.com',
    password: 'WrongPassword456!'
  }));

  assert(badLoginRes.status === 401, `Invalid login returns HTTP 401 (got HTTP ${badLoginRes.status})`);
  assert(
    badLoginRes.body &&
    badLoginRes.body.message === 'Incorrect username/email or password. Please try again.',
    `Error message is safe and descriptive: "${badLoginRes.body?.message}"`
  );
  assert(
    !JSON.stringify(badLoginRes.body).toLowerCase().includes('exception') &&
    !JSON.stringify(badLoginRes.body).toLowerCase().includes('stacktrace'),
    'No sensitive stack trace or exception internals leaked in error response'
  );

  // 1.2 User Registration or Login
  const testEmail = `qa_tester_${Date.now()}@careeriq.com`;
  const testPassword = 'Password123!';
  const regPayload = JSON.stringify({
    fullName: 'CareerIQ QA Specialist',
    email: testEmail,
    password: testPassword,
    confirmPassword: testPassword,
    mobileNumber: `91${Math.floor(10000000 + Math.random() * 90000000)}`
  });

  const regRes = await request('POST', '/api/auth/register', regPayload);
  let authToken = null;
  if (regRes.status === 201 || regRes.status === 200) {
    authToken = regRes.body?.token || regRes.body?.data?.token;
    assert(!!authToken, 'Registered test user and received valid JWT token');
  } else {
    // Attempt fallback login
    const loginRes = await request('POST', '/api/auth/login', JSON.stringify({
      email: 'test@careeriq.com',
      password: 'Password123!'
    }));
    authToken = loginRes.body?.token;
    assert(!!authToken, 'Logged in with existing test user and received valid JWT token');
  }

  const authHeaders = { 'Authorization': `Bearer ${authToken}` };

  // -------------------------------------------------------------------------
  // TEST GROUP 2: INTERVIEW CURRICULUM EXPANSION (ITEM 2)
  // -------------------------------------------------------------------------
  console.log('\n--- TEST GROUP 2: INTERVIEW PREPARATION EXPANDED CURRICULUM ---');

  const catRes = await request('GET', '/api/interview/curriculum/categories', null, authHeaders);
  assert(catRes.status === 200, 'Categories endpoint returns HTTP 200');
  assert(Array.isArray(catRes.body), 'Categories is an array');

  const expectedCategories = [
    'Angular',
    'Data Structures and Algorithms',
    'Java 21',
    'PostgreSQL',
    'Spring Boot',
    'Spring Security',
    'System Design'
  ];

  for (const expCat of expectedCategories) {
    assert(catRes.body.includes(expCat), `Category list includes "${expCat}"`);
  }

  const expectedCounts = {
    'Angular': 24,
    'Data Structures and Algorithms': 28,
    'Java 21': 30,
    'PostgreSQL': 28,
    'Spring Boot': 28,
    'Spring Security': 24,
    'System Design': 29
  };

  let totalSubsectionsFound = 0;
  const sampleSubsectionIds = {};

  for (const [cat, expCount] of Object.entries(expectedCounts)) {
    const subRes = await request('GET', `/api/interview/curriculum/${encodeURIComponent(cat)}/subsections`, null, authHeaders);
    assert(subRes.status === 200, `Subsections for "${cat}" returns HTTP 200`);
    assert(subRes.body.length === expCount, `"${cat}" has ${expCount} subsections (got ${subRes.body.length})`);
    totalSubsectionsFound += subRes.body.length;
    sampleSubsectionIds[cat] = subRes.body[subRes.body.length - 1].id; // Pick a newly added subsection
  }

  assert(totalSubsectionsFound === 191, `Total curriculum subsections count is 191 across all 7 disciplines (got ${totalSubsectionsFound})`);

  // Test Learning Content for multiple difficulty levels
  const testSubId = sampleSubsectionIds['Java 21']; // "java-21-locks-synchronizers-and-atomic-variables"
  for (const diff of ['Entry', 'Mid', 'Senior']) {
    const learnRes = await request('GET', `/api/interview/subsections/${testSubId}?difficulty=${diff}`, null, authHeaders);
    assert(learnRes.status === 200, `Retrieved ${diff} learning content for "${testSubId}"`);
    const content = learnRes.body;
    assert(content.difficulty === diff, `Difficulty correctly set to ${diff}`);
    assert(content.introduction && content.introduction.length > 20, `${diff} introduction is populated and meaningful`);
    assert(content.detailedExplanation && content.detailedExplanation.length > 50, `${diff} detailedExplanation is comprehensive`);
    assert(Array.isArray(content.keyConcepts) && content.keyConcepts.length >= 3, `${diff} key concepts has at least 3 items`);
    assert(content.codeSnippet && content.codeSnippet.length > 30, `${diff} code snippet is non-empty and well-structured`);
    assert(Array.isArray(content.commonInterviewQuestions) && content.commonInterviewQuestions.length >= 3, `${diff} interview questions populated`);
    assert(Array.isArray(content.realWorldApplications) && content.realWorldApplications.length >= 2, `${diff} real world applications populated`);
  }

  // Test Mark Learning Completed
  const completeRes = await request('POST', `/api/interview/subsections/${testSubId}/complete-learning`, null, authHeaders);
  assert(completeRes.status === 200 && completeRes.body?.completed === true, 'Marked subsection learning as completed');

  // Test Start Quiz for subsection
  const startQuizRes = await request('POST', '/api/interview/quizzes/start', JSON.stringify({
    category: 'Java 21',
    subsectionId: testSubId,
    difficulty: 'Senior'
  }), authHeaders);
  assert(startQuizRes.status === 201, `Quiz successfully started (HTTP 201, Attempt ID: ${startQuizRes.body?.attemptId})`);
  assert(Array.isArray(startQuizRes.body?.questions) && startQuizRes.body.questions.length === 10, 'Quiz returned 10 curated questions');

  // -------------------------------------------------------------------------
  // TEST GROUP 3: JOB APPLICATIONS (ITEM 1)
  // -------------------------------------------------------------------------
  console.log('\n--- TEST GROUP 3: JOB APPLICATIONS (CLEAN STRUCTURE) ---');

  const appPayload = JSON.stringify({
    companyName: 'Apex Cloud Innovations',
    jobTitle: 'Principal Platform Engineer',
    jobUrl: 'https://careers.apexcloud.io/jobs/principal-pe',
    salary: '$185,000 / yr',
    status: 'APPLIED',
    notes: 'Submitted via company career portal with custom portfolio.'
  });

  const addAppRes = await request('POST', '/api/applications', appPayload, authHeaders);
  assert(addAppRes.status === 200 || addAppRes.status === 201, `Created application (HTTP ${addAppRes.status})`);
  assert(addAppRes.body?.companyName === 'Apex Cloud Innovations', 'Application company name matches');
  assert(addAppRes.body?.stage === 'APPLIED' || addAppRes.body?.status === 'APPLIED', 'Application defaults to APPLIED stage');

  const listAppRes = await request('GET', '/api/applications', null, authHeaders);
  assert(listAppRes.status === 200, 'Applications listing returned HTTP 200');
  const foundApp = listAppRes.body.find(a => a.companyName === 'Apex Cloud Innovations');
  assert(!!foundApp, 'Newly created application appears in applications list');

  // -------------------------------------------------------------------------
  // TEST GROUP 4: USER PREFERENCES & THEME PERSISTENCE (ITEMS 3, 4, 5, 6)
  // -------------------------------------------------------------------------
  console.log('\n--- TEST GROUP 4: USER PREFERENCES PERSISTENCE ---');

  const prefPayload = JSON.stringify({
    theme: 'system',
    accentColor: 'emerald',
    fontSize: 'medium',
    sidebarCollapsed: true,
    reducedMotion: true,
    highContrast: false
  });

  const savePrefRes = await request('PUT', '/api/auth/preferences', prefPayload, authHeaders);
  assert(savePrefRes.status === 200, 'Saved user preferences (HTTP 200)');
  assert(savePrefRes.body?.theme?.toLowerCase() === 'system', 'Theme persisted as "system"');
  assert(savePrefRes.body?.accentColor === 'emerald', 'Accent persisted as "emerald"');
  assert(savePrefRes.body?.sidebarCollapsed === true, 'sidebarCollapsed persisted as true');
  assert(savePrefRes.body?.reducedMotion === true, 'reducedMotion persisted as true');

  const getPrefRes = await request('GET', '/api/auth/preferences', null, authHeaders);
  assert(getPrefRes.status === 200, 'Retrieved user preferences (HTTP 200)');
  assert(getPrefRes.body?.theme?.toLowerCase() === 'system', 'Retrieved theme matches "system"');
  assert(getPrefRes.body?.accentColor === 'emerald', 'Retrieved accent matches "emerald"');
  assert(getPrefRes.body?.sidebarCollapsed === true, 'Retrieved sidebarCollapsed matches true');
  assert(getPrefRes.body?.reducedMotion === true, 'Retrieved reducedMotion matches true');

  // -------------------------------------------------------------------------
  // TEST GROUP 5: FRONTEND ARTIFACTS & COPY VERIFICATION (ITEMS 1, 8, 9)
  // -------------------------------------------------------------------------
  console.log('\n--- TEST GROUP 5: FRONTEND TEMPLATES & CSS VERIFICATION ---');

  const navbarTs = fs.readFileSync(path.join(__dirname, '../frontend/src/app/shared/components/navbar/navbar.component.ts'), 'utf-8');
  assert(navbarTs.includes('Chanumolu Vamsi Mohan Krishna'), 'Navbar contains owner name: Chanumolu Vamsi Mohan Krishna');
  assert(navbarTs.includes('vamsichanumolu72@gmail.com'), 'Navbar contains owner email: vamsichanumolu72@gmail.com');
  assert(navbarTs.includes('6300565465'), 'Navbar contains owner phone: 6300565465');
  assert(navbarTs.includes('Incorrect username/email or password. Please try again.'), 'Navbar sets correct error message on 401');

  const settingsTs = fs.readFileSync(path.join(__dirname, '../frontend/src/app/pages/settings/settings.component.ts'), 'utf-8');
  assert(settingsTs.includes('Chanumolu Vamsi Mohan Krishna'), 'Settings contains owner name: Chanumolu Vamsi Mohan Krishna');
  assert(settingsTs.includes('vamsichanumolu72@gmail.com'), 'Settings contains owner email');
  assert(settingsTs.includes('6300565465'), 'Settings contains owner phone');

  const appHtml = fs.readFileSync(path.join(__dirname, '../frontend/src/app/app.component.html'), 'utf-8');
  assert(appHtml.includes('Developed by Vamsi Chanumolu'), 'Footer contains "Developed by Vamsi Chanumolu" credit');

  const appTs = fs.readFileSync(path.join(__dirname, '../frontend/src/app/pages/applications/applications.component.ts'), 'utf-8');
  assert(!appTs.includes('<th>Next Step / Contact</th>'), 'Applications table does not have Next Step / Contact column');
  assert(!appTs.includes('In Review'), 'Applications table does not contain "In Review" placeholders');

  const stylesCss = fs.readFileSync(path.join(__dirname, '../frontend/src/styles.css'), 'utf-8');
  assert(stylesCss.includes('[data-theme="light"]'), 'styles.css has [data-theme="light"] global definitions');
  assert(stylesCss.includes('[data-reduced-motion="true"]'), 'styles.css has [data-reduced-motion="true"] accessibility overrides');
  assert(stylesCss.includes('--primary'), 'styles.css configures dynamic --primary accent custom properties');

  console.log('\n================================================================');
  console.log(`   ALL VERIFICATIONS PASSED: ${passedTests} / ${totalTests} TESTS SUCCEEDED`);
  console.log('================================================================\n');
}

runTests().catch(err => {
  console.error('\nVerification Error:', err);
  process.exit(1);
});
