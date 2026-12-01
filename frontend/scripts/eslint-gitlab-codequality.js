/**
 * ESLint formatter that writes GitLab's Code Quality report format (Code Climate JSON),
 * so lint findings show up in merge requests and the pipeline's Code Quality tab.
 *
 * Usage (from frontend/):
 *   npx eslint . --format ./scripts/eslint-gitlab-codequality.js --output-file ../gl-code-quality-report.json
 *
 * Paths are made relative to the repository root, as GitLab expects.
 */
const crypto = require('crypto');
const path = require('path');

const repoRoot = process.env.CI_PROJECT_DIR || path.resolve(__dirname, '..', '..');

module.exports = results => {
  const issues = [];
  for (const result of results) {
    const file = path.relative(repoRoot, result.filePath).split(path.sep).join('/');
    for (const message of result.messages) {
      const rule = message.ruleId || 'eslint';
      const line = message.line || 1;
      issues.push({
        type: 'issue',
        check_name: rule,
        description: `${message.message} (${rule})`,
        categories: ['Style'],
        severity: message.fatal || message.severity === 2 ? 'major' : 'minor',
        fingerprint: crypto
          .createHash('md5')
          .update(`${file}:${line}:${rule}:${message.message}`)
          .digest('hex'),
        location: { path: file, lines: { begin: line } },
      });
    }
  }
  return JSON.stringify(issues, null, 2);
};
