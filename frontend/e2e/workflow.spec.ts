import { expect, test, type Page } from '@playwright/test';

async function createProject(page: Page, name: string) {
  await page.goto('/projects');
  await page.getByRole('button', { name: 'Новый проект', exact: true }).click();
  await page.getByLabel('Название проекта', { exact: true }).fill(name);
  await page.getByLabel('Путь к исходникам', { exact: true }).fill('demo-monolith');
  await page
    .getByRole('dialog')
    .getByRole('button', { name: 'Подключить проект', exact: true })
    .click();
  await expect(page.getByRole('heading', { name, exact: true })).toBeVisible();
}

test('project → analysis → graph → evidence → journal → report → history', async ({
  page,
}, testInfo) => {
  const errors: string[] = [];
  page.on('pageerror', (error) => errors.push(error.message));
  await page.goto('/projects');
  await expect(page.getByRole('heading', { name: /Ваши проекты/ })).toBeVisible();
  await expect(page.getByText('Backend подключён', { exact: true })).toBeVisible();
  await page.screenshot({ path: testInfo.outputPath('projects.png'), fullPage: true });
  const name = `Demo ${testInfo.project.name} ${Date.now()}`;
  await createProject(page, name);
  await page.getByRole('button', { name: /Запустить исследование/ }).click();
  await expect(page.locator('.status-badge.completed')).toHaveText('Завершён');
  const currentRunId = new URL(page.url()).pathname.split('/').at(-1)!;
  const backendResult = await (await page.request.get(`/api/v1/runs/${currentRunId}`)).json();
  await expect(page.locator('.react-flow__node')).toHaveCount(
    backendResult.result.components.length,
  );
  await page.locator('.analysis-results').scrollIntoViewIfNeeded();
  await page.screenshot({ path: testInfo.outputPath('architecture.png'), fullPage: true });
  await page.locator('.react-flow__node').filter({ hasText: 'OrderService' }).click();
  await expect(
    page.getByRole('complementary', { name: 'Основания выбранного вывода' }),
  ).toBeVisible();
  await page.getByRole('button', { name: /OrderService.java/ }).click();
  await expect(page.locator('.source-code')).toContainText('public class OrderService');
  await expect(page.locator('.source-line.highlight')).toHaveCount(1);
  await page.screenshot({ path: testInfo.outputPath('evidence.png'), fullPage: true });
  expect(
    await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth + 1),
  ).toBe(true);
  await page.getByRole('tab', { name: /Журнал агента/ }).click();
  await expect(page.getByText('Результат проверен', { exact: true })).toBeVisible();
  const downloaded = page.waitForEvent('download');
  await page.getByRole('button', { name: 'Скачать отчёт', exact: true }).click();
  expect((await downloaded).suggestedFilename()).toMatch(/^architecture-.+\.md$/);
  await page.getByRole('tab', { name: 'Отчёт', exact: true }).click();
  await expect(page.locator('.markdown-report')).toContainText('Архитектура проекта');
  await page.reload();
  await expect(page.getByRole('heading', { name, exact: true })).toBeVisible();
  await page.getByRole('link', { name: 'История', exact: true }).click();
  await expect(page.locator('.history-table tbody tr')).toHaveCount(1);
  await expect(page.locator('.history-table')).toContainText('Завершён');
  expect(errors).toEqual([]);
});

test('invalid source path stays in the form and displays the actual API error', async ({
  page,
}) => {
  await page.goto('/projects');
  await page.getByRole('button', { name: 'Новый проект', exact: true }).click();
  await page.getByLabel('Название проекта', { exact: true }).fill('Invalid path');
  await page.getByLabel('Путь к исходникам', { exact: true }).fill('../../outside');
  await page
    .getByRole('dialog')
    .getByRole('button', { name: 'Подключить проект', exact: true })
    .click();
  await expect(page.getByRole('dialog')).toBeVisible();
  await expect(page.getByRole('alert')).toContainText('escapes repository root');
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog')).toHaveCount(0);
});

test('offline state recovers after retry', async ({ page }) => {
  await page.route('**/api/v1/**', (route) => route.abort('connectionrefused'));
  await page.goto('/projects');
  await expect(page.getByText('Backend недоступен', { exact: true })).toBeVisible();
  await expect(page.getByRole('alert')).toBeVisible();
  await page.unroute('**/api/v1/**');
  await page.getByRole('button', { name: 'Повторить', exact: true }).click();
  await expect(page.getByRole('alert')).toHaveCount(0);
  await expect(page.getByRole('heading', { name: /Подключённые проекты/ })).toBeVisible();
});

test('cancellation shows request state and then the terminal status', async ({ page }) => {
  const name = `Cancel ${Date.now()}`;
  await createProject(page, name);
  const projectId = new URL(page.url()).pathname.split('/').at(-1)!;
  const runId = '00000000-0000-4000-8000-000000000001';
  let cancelled = false;
  const run = {
    id: runId,
    projectId,
    task: 'Cancellation UI fixture',
    status: 'RUNNING',
    provider: 'demo',
    model: 'deterministic-demo',
    createdAt: new Date().toISOString(),
    startedAt: new Date().toISOString(),
    finishedAt: null,
    cancelRequested: false,
    snapshotHash: null,
    result: null,
    error: null,
    inputTokens: 0,
    outputTokens: 0,
  };
  await page.route(`**/api/v1/projects/${projectId}/runs`, (route) =>
    route.fulfill({ json: run, status: 202 }),
  );
  await page.route(`**/api/v1/runs/${runId}`, (route) =>
    route.fulfill({
      json: cancelled
        ? {
            ...run,
            status: 'CANCELLED',
            cancelRequested: true,
            finishedAt: new Date().toISOString(),
          }
        : run,
    }),
  );
  await page.route(`**/api/v1/runs/${runId}/steps`, (route) => route.fulfill({ json: [] }));
  await page.route(`**/api/v1/runs/${runId}/cancel`, (route) => {
    cancelled = true;
    return route.fulfill({ json: { ...run, cancelRequested: true } });
  });
  await page.getByRole('button', { name: /Запустить исследование/ }).click();
  await expect(page.locator('.status-badge.running')).toHaveText('Исследуется');
  await page.getByRole('button', { name: 'Остановить', exact: true }).click();
  await expect(page.locator('.status-badge.cancelled')).toHaveText('Отменён');
});
