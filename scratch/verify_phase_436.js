const http = require('http');

function post(path, body, token) {
  return new Promise((resolve, reject) => {
    const data = JSON.stringify(body);
    const req = http.request({
      hostname: 'localhost',
      port: 8080,
      path: path,
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Content-Length': Buffer.byteLength(data),
        ...(token ? { 'Authorization': 'Bearer ' + token } : {})
      }
    }, res => {
      let chunks = '';
      res.on('data', c => chunks += c);
      res.on('end', () => {
        try {
          resolve({ status: res.statusCode, data: JSON.parse(chunks) });
        } catch (e) {
          resolve({ status: res.statusCode, text: chunks });
        }
      });
    });
    req.on('error', reject);
    req.write(data);
    req.end();
  });
}

function get(path, token) {
  return new Promise((resolve, reject) => {
    const req = http.request({
      hostname: 'localhost',
      port: 8080,
      path: path,
      method: 'GET',
      headers: {
        'Accept': 'application/json',
        ...(token ? { 'Authorization': 'Bearer ' + token } : {})
      }
    }, res => {
      let chunks = '';
      res.on('data', c => chunks += c);
      res.on('end', () => {
        try {
          resolve({ status: res.statusCode, data: JSON.parse(chunks) });
        } catch (e) {
          resolve({ status: res.statusCode, text: chunks });
        }
      });
    });
    req.on('error', reject);
    req.end();
  });
}

async function run() {
  console.log('--- PHASE 4.3.6 LIVE RUNTIME VERIFICATION ---');

  // Step 1: Login
  console.log('1. Authenticating test user live_test@careeriq.com...');
  const loginRes = await post('/api/auth/login', {
    email: 'live_test@careeriq.com',
    password: 'TestPass123!'
  });
  if (loginRes.status !== 200 || !loginRes.data.token) {
    throw new Error('Login failed: ' + JSON.stringify(loginRes));
  }
  const token = loginRes.data.token;
  console.log('   Authenticated successfully! User ID:', loginRes.data.user.id);

  // Step 2: Search for Java jobs
  console.log('2. Executing live job search (query: "Java Developer")...');
  const searchRes = await get('/api/jobs/search?query=Java%20Developer&page=1&limit=12&provider=all', token);
  if (searchRes.status !== 200 || !searchRes.data.jobs || searchRes.data.jobs.length === 0) {
    throw new Error('Live search failed or returned 0 jobs: ' + JSON.stringify(searchRes));
  }
  console.log(`   Search successful! Total results: ${searchRes.data.totalResults}, Retrieved: ${searchRes.data.jobs.length}`);
  const remotiveJob = searchRes.data.jobs.find(j => j.providerName === 'REMOTIVE') || searchRes.data.jobs[0];
  console.log(`   Selected target job: "${remotiveJob.title}" at "${remotiveJob.company}"`);
  console.log(`   External ID: ${remotiveJob.externalJobId}, Application URL: ${remotiveJob.applicationUrl}`);

  // Step 3: Issue 2 Verification - Bookmark / Save Posting
  console.log('\n3. Testing Issue 2: Bookmark External Remotive Job (POST /api/jobs/save-posting)...');

  // Ensure starting from unsaved state for deterministic test
  let saveRes1 = await post('/api/jobs/save-posting', remotiveJob, token);
  console.log('   First toggle response:', saveRes1.data);
  if (!saveRes1.data.saved) {
    // If it was already saved and now untoggled, toggle it back on to test saving
    saveRes1 = await post('/api/jobs/save-posting', remotiveJob, token);
    console.log('   Second toggle response (now saved):', saveRes1.data);
  }

  if (saveRes1.status !== 200 || !saveRes1.data.saved || !saveRes1.data.jobId) {
    throw new Error('Save posting failed: ' + JSON.stringify(saveRes1));
  }
  const persistedJobId = saveRes1.data.jobId;
  console.log('   Persisted job ID in PostgreSQL:', persistedJobId);

  // Verify it appears in GET /api/jobs/saved
  const savedListRes = await get('/api/jobs/saved', token);
  console.log(`   GET /api/jobs/saved returned ${savedListRes.data.length} saved jobs.`);
  const inSavedList = savedListRes.data.find(j => j.id === persistedJobId);
  if (!inSavedList) {
    throw new Error('Saved job not found in GET /api/jobs/saved!');
  }
  console.log('   Verified: Job successfully retrieved from PostgreSQL saved_jobs table!');

  // Verify re-search enriches with isSaved=true and populated id
  const searchRes2 = await get('/api/jobs/search?query=Java%20Developer&page=1&limit=12&provider=all', token);
  const enrichedJob = searchRes2.data.jobs.find(j => j.externalJobId === remotiveJob.externalJobId || j.id === persistedJobId);
  console.log(`   Search re-query: Job "${enrichedJob.title}" has isSaved=${enrichedJob.isSaved}, id=${enrichedJob.id}`);
  if (!enrichedJob.isSaved || enrichedJob.id !== persistedJobId) {
    throw new Error('Search result did not enrich external job with isSaved=true and persistent ID!');
  }
  console.log('   Verified: Live search feed correctly enriches external job with user saved state!');

  // Toggle off and on
  const unsaveRes = await post('/api/jobs/save-posting', remotiveJob, token);
  console.log('   Toggling bookmark off:', unsaveRes.data);
  if (unsaveRes.data.saved !== false) {
    throw new Error('Toggle unsave failed!');
  }
  const reSaveRes = await post('/api/jobs/save-posting', remotiveJob, token);
  console.log('   Re-saving bookmark:', reSaveRes.data);
  if (reSaveRes.data.saved !== true) {
    throw new Error('Re-saving failed!');
  }

  // Step 4: Issue 1 Verification - Apply for Posting & Employer URL
  console.log('\n4. Testing Issue 1: Track Application & Save External Job Portal (POST /api/jobs/apply-posting)...');
  const applyPayload = {
    posting: remotiveJob,
    resumeId: 6,
    expectedSalary: '$145,000 / year',
    recruiterContact: 'recruiter@remotive.com',
    notes: 'Applied via CareerIQ external application portal integration'
  };
  const applyRes1 = await post('/api/jobs/apply-posting', applyPayload, token);
  console.log('   Apply response status:', applyRes1.status);
  console.log('   Apply response body:', applyRes1.data);
  if (applyRes1.status !== 201 || !applyRes1.data.jobUrl) {
    throw new Error('Apply posting failed: ' + JSON.stringify(applyRes1));
  }
  const expectedUrl = remotiveJob.applicationUrl || remotiveJob.canonicalUrl;
  console.log(`   Application created with employer URL: ${applyRes1.data.jobUrl}`);
  if (applyRes1.data.jobUrl !== expectedUrl) {
    throw new Error(`Job URL mismatch: expected ${expectedUrl}, got ${applyRes1.data.jobUrl}`);
  }

  // Verify duplicate prevention on second apply
  console.log('   Testing duplicate submission prevention...');
  const applyPayload2 = {
    ...applyPayload,
    notes: 'Updated notes on re-application attempt'
  };
  const applyRes2 = await post('/api/jobs/apply-posting', applyPayload2, token);
  console.log('   Second apply response status:', applyRes2.status);
  console.log('   Second apply ID:', applyRes2.data.id, 'Notes:', applyRes2.data.notes);
  if (applyRes2.data.id !== applyRes1.data.id) {
    throw new Error('Duplicate application row was created instead of updating existing!');
  }
  console.log('   Verified: Duplicate application was prevented; existing record updated in PostgreSQL!');

  // Verify applications list
  const appsRes = await get('/api/applications', token);
  console.log(`   GET /api/applications returned ${appsRes.data.length} applications.`);
  const foundApp = appsRes.data.find(a => a.id === applyRes1.data.id);
  if (!foundApp) {
    throw new Error('Application not found in GET /api/applications!');
  }
  console.log(`   Verified: Application correctly persisted with company: "${foundApp.companyName}", title: "${foundApp.jobTitle}", url: "${foundApp.jobUrl}"`);

  // Step 5: Issue 3 Verification - AI Resume Matching
  console.log('\n5. Testing Issue 3: AI Resume Matching (POST /api/jobs/match-description & /{id}/match-resume)...');
  const matchDescRes = await post('/api/jobs/match-description', {
    resumeId: 6,
    targetTitle: remotiveJob.title,
    company: remotiveJob.company,
    description: remotiveJob.description
  }, token);

  console.log('   match-description response status:', matchDescRes.status);
  if (matchDescRes.status !== 200 || matchDescRes.data.overallMatchScore == null) {
    throw new Error('match-description failed: ' + JSON.stringify(matchDescRes));
  }
  console.log(`   Match Analysis Result for "${matchDescRes.data.jobTitle}":`);
  console.log(`   Overall Score: ${matchDescRes.data.overallMatchScore}%`);
  console.log(`   Skills Score: ${matchDescRes.data.skillsMatchScore}%, Experience Score: ${matchDescRes.data.experienceRelevanceScore}%, Keyword Score: ${matchDescRes.data.keywordAlignmentScore}%`);
  console.log(`   Matching Skills: ${matchDescRes.data.matchingSkills.join(', ')}`);
  console.log(`   Missing Skills: ${matchDescRes.data.missingSkills.join(', ')}`);
  console.log(`   Explanation: ${matchDescRes.data.scoreCalculationExplanation}`);

  // Test match with job ID
  console.log(`\n   Testing match with persistent job ID ${persistedJobId}...`);
  const matchJobRes = await post(`/api/jobs/${persistedJobId}/match-resume?resumeId=6`, {}, token);
  console.log('   match-resume response status:', matchJobRes.status);
  if (matchJobRes.status !== 200 || matchJobRes.data.overallMatchScore == null) {
    throw new Error('match-resume failed: ' + JSON.stringify(matchJobRes));
  }
  console.log(`   Persistent Job Match Score: ${matchJobRes.data.overallMatchScore}%`);

  // Test match history
  const historyRes = await get('/api/jobs/matches/history', token);
  console.log(`   GET /api/jobs/matches/history returned ${historyRes.data.length} match records.`);
  if (historyRes.data.length === 0) {
    throw new Error('Match audit history empty!');
  }
  console.log('   Verified: Resume matches stored in PostgreSQL match audit table!');

  // Step 6: Multi-User Isolation Verification
  console.log('\n6. Testing Multi-User Isolation with a second user...');
  const user2Email = `user2_${Date.now()}@careeriq.com`;
  const reg2 = await post('/api/auth/register', {
    email: user2Email,
    fullName: 'User Two Isolation',
    password: 'TestPass123!',
    confirmPassword: 'TestPass123!'
  });
  console.log('   User 2 registration status:', reg2.status);
  const token2 = reg2.data.token;

  // Verify User 2 has 0 saved jobs
  const user2Saved = await get('/api/jobs/saved', token2);
  console.log(`   User 2 GET /api/jobs/saved count: ${user2Saved.data.length} (Expected: 0)`);
  if (user2Saved.data.length !== 0) {
    throw new Error('Multi-user isolation leak: User 2 sees User 1 saved jobs!');
  }

  // Verify User 2 search returns the external job with isSaved=false
  const user2Search = await get('/api/jobs/search?query=Java%20Developer&page=1&limit=12&provider=all', token2);
  const user2Job = user2Search.data.jobs.find(j => j.id === persistedJobId || j.externalJobId === remotiveJob.externalJobId);
  console.log(`   User 2 search: Job "${user2Job.title}" has isSaved=${user2Job.isSaved} (Expected: false)`);
  if (user2Job.isSaved) {
    throw new Error('Multi-user isolation leak: User 2 sees job marked as saved!');
  }

  // Verify User 2 has 0 applications
  const user2Apps = await get('/api/applications', token2);
  console.log(`   User 2 GET /api/applications count: ${user2Apps.data.length} (Expected: 0)`);
  if (user2Apps.data.length !== 0) {
    throw new Error('Multi-user isolation leak: User 2 sees User 1 applications!');
  }
  console.log('   Verified: Complete multi-user isolation on saved jobs, search state, and applications!');

  console.log('\n=== ALL PHASE 4.3.6 VERIFICATIONS PASSED SUCCESSFULLY ===');
}

run().catch(err => {
  console.error('\n❌ VERIFICATION FAILED:', err);
  process.exit(1);
});
