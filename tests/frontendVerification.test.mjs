import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = path.resolve(import.meta.dirname, '..');

function walkFiles(dir, exts) {
  const out = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      out.push(...walkFiles(full, exts));
    } else if (exts.some((ext) => entry.name.endsWith(ext))) {
      out.push(full);
    }
  }
  return out;
}

test('Phase 11 routes and sidebar modules are registered', () => {
  const routes = fs.readFileSync(path.join(root, 'src/routes/AppRoutes.tsx'), 'utf8');
  const sidebar = fs.readFileSync(path.join(root, 'src/components/layout/Sidebar.tsx'), 'utf8');

  for (const routePath of [
    '/onboarding', '/billing', '/support', '/privacy', '/admin', '/ai/recruitment-hub', '/ai/workflows-copilot', '/admin/ai',
    '/developer', '/marketplace', '/enterprise/whitelabel-sso', '/partners', '/admin/marketplace'
  ]) {
    assert.ok(routes.includes(`path="${routePath}"`), `Missing route: ${routePath}`);
    assert.ok(sidebar.includes(`to: '${routePath}'`), `Missing sidebar link: ${routePath}`);
  }
  assert.ok(routes.includes('path="/welcome"'), 'Missing /welcome route');
});

test('Frontend pages contain zero mock data imports and zero legacy dark background hex colors', () => {
  const pageFiles = walkFiles(path.join(root, 'src/pages'), ['.ts', '.tsx']);
  assert.ok(pageFiles.length >= 20, 'Expected at least 20 page components');

  for (const file of pageFiles) {
    const content = fs.readFileSync(file, 'utf8');
    assert.equal(/from ['"]@\/data\/mock/i.test(content), false, `Mock import found in ${file}`);
    assert.equal(content.includes('#0D1117'), false, `Legacy dark background #0D1117 found in ${file}`);
    assert.equal(content.includes('#F9FAFB'), false, `Legacy light-on-dark text #F9FAFB found in ${file}`);
  }
});

test('Phase 11 & 12 API client defines all required enterprise and AI modules', () => {
  const api = fs.readFileSync(path.join(root, 'src/services/hireflowApi.ts'), 'utf8');
  for (const symbol of ['subscriptionApi', 'billingApi', 'onboardingApi', 'supportApi', 'platformOpsApi', 'privacyApi', 'applicationsApi', 'phase12AiApi', 'aiAdminApi', 'ecosystemApi']) {
    assert.ok(api.includes(`export const ${symbol}`), `Missing API module: ${symbol}`);
  }
});

test('Production deployment files enforce internal DB isolation and non-root containers', () => {
  const prodCompose = fs.readFileSync(path.join(root, 'docker-compose.prod.yml'), 'utf8');
  assert.ok(prodCompose.includes('internal: true'), 'Internal network must isolate DB and Redis');
  assert.equal(/\n\s*-\s*["']?5432:5432/.test(prodCompose), false, 'Postgres port 5432 must not be published in prod compose');

  const backendDocker = fs.readFileSync(path.join(root, 'Dockerfile.backend'), 'utf8');
  assert.ok(backendDocker.includes('USER appuser'), 'Backend container must run as non-root');
  assert.ok(backendDocker.includes('/actuator/health/readiness'), 'Backend healthcheck must probe readiness');

  const frontendDocker = fs.readFileSync(path.join(root, 'Dockerfile.frontend'), 'utf8');
  assert.ok(frontendDocker.includes('USER appuser'), 'Frontend nginx container must run as non-root');
});
