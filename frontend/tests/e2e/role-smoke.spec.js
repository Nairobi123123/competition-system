import { test, expect } from '@playwright/test'

const roles = [
  {
    role: '学生',
    username: '2023001',
    home: '/student/dashboard',
    paths: ['/student/contests', '/student/teams', '/student/awards', '/student/credits', '/student/messages']
  },
  {
    role: '教师',
    username: 't001',
    home: '/teacher/dashboard',
    paths: ['/teacher/pending', '/teacher/teams', '/teacher/works', '/teacher/achievements', '/teacher/messages']
  },
  {
    role: '学院管理员',
    username: 'c001',
    home: '/college/dashboard',
    paths: ['/college/register', '/college/award', '/college/credit', '/college/fund', '/college/messages', '/college/stats']
  },
  {
    role: '学校管理员',
    username: 's001',
    home: '/school/dashboard',
    paths: ['/school/contests', '/school/editions', '/school/register', '/school/credit', '/school/messages', '/school/stats']
  },
  {
    role: '评审专家',
    username: 'e001',
    home: '/expert/tasks',
    paths: ['/expert/tasks', '/expert/messages']
  },
  {
    role: '系统管理员',
    username: 'admin',
    home: '/sys/dashboard',
    paths: ['/sys/org', '/sys/roles', '/sys/dict', '/sys/flow', '/sys/logs']
  }
]

for (const account of roles) {
  test(`${account.role}登录并访问主要页面`, async ({ page }) => {
    const pageErrors = []
    page.on('pageerror', error => pageErrors.push(error.message))

    await page.goto('/login')
    await page.locator('.test-account').filter({ hasText: account.username }).click()
    const [loginResponse] = await Promise.all([
      page.waitForResponse(response =>
        response.url().includes('/api/auth/login') && response.request().method() === 'POST'
      ),
      page.getByRole('button', { name: /登\s*录/ }).click()
    ])
    expect(loginResponse.status()).toBe(200)
    const loginBody = await loginResponse.json()
    expect(loginBody.code, JSON.stringify(loginBody)).toBe(200)
    await expect(page).toHaveURL(new RegExp(escapeRegex(account.home) + '$'))
    await expect(page.locator('.role-tag')).toContainText(account.role)

    for (const path of account.paths) {
      await page.goto(path)
      await expect(page).toHaveURL(new RegExp(escapeRegex(path) + '$'))
      await expect(page.locator('.content')).toBeVisible()
      await expect(page.locator('.content')).not.toContainText('无法连接后端服务')
    }

    await page.goto('/profile')
    await expect(page).toHaveURL(/\/profile$/)
    await expect(page.locator('.content')).toContainText('账号资料')
    await expect(page.locator('.content')).toContainText('联系方式')

    if (account.username === 's001') {
      await page.goto('/school/dashboard')
      await expect(page.getByRole('heading', { name: '我的待办' })).toBeVisible()
      await expect(page.getByText('截止与待办提醒')).toBeVisible()
      await expect(page.getByText('获奖复核', { exact: true })).toHaveCount(0)
      await expect(page.getByRole('button', { name: '立即执行提醒' })).toBeVisible()
      await page.goto('/school/register')
      await page.getByText('分配记录', { exact: true }).click()
      await expect(page.getByRole('heading', { name: '评审分配与处理记录' })).toBeVisible()
    }
    if (account.username === 'c001') {
      await page.goto('/college/register')
      await expect(page.getByText('学院报名审核')).toBeVisible()
    }
    if (account.username === 's001') {
      await page.goto('/school/config')
      await expect(page.getByRole('heading', { name: '业务取值' })).toBeVisible()
      await expect(page.getByText('报名、作品、评审与推荐')).toBeVisible()
      await expect(page.getByText('每名学生累计已入账和审批中的学分不能超过 15 分。')).toBeVisible()
      await expect(page.getByText('国际级', { exact: true })).toHaveCount(0)
    }
    if (account.username === 'admin') {
      await page.goto('/sys/roles')
      await expect(page.locator('.content')).toContainText('教师只审批经费')
      await expect(page.locator('.content')).not.toContainText('班级隔离')
      await page.goto('/sys/dict')
      await expect(page.getByRole('heading', { name: '竞赛类别管理' })).toBeVisible()
      await expect(page.getByText('TEAM', { exact: true }).first()).toBeVisible()
      await page.goto('/sys/flow')
      await expect(page.getByText('APPROVED', { exact: true }).first()).toBeVisible()
    }
    if (account.username === '2023001') {
      await page.goto('/student/teams')
      await expect(page.getByRole('heading', { name: '我的队伍' })).toBeVisible()
    }

    expect(pageErrors).toEqual([])
  })
}

test('学校管理员可区分竞赛档案与届次配置', async ({ page }) => {
  await page.goto('/login')
  await page.locator('.test-account').filter({ hasText: 's001' }).click()
  await Promise.all([
    page.waitForResponse(response =>
      response.url().includes('/api/auth/login') && response.request().method() === 'POST'
    ),
    page.getByRole('button', { name: /登\s*录/ }).click()
  ])

  await page.goto('/school/contests')
  await page.getByRole('button', { name: '编辑档案' }).first().click()
  const profileDialog = page.locator('.el-dialog').filter({ hasText: '编辑竞赛档案' })
  await expect(profileDialog).toContainText('时间、赛制、人数、评审专家数和预算属于具体届次')
  await profileDialog.getByRole('button', { name: '取消' }).click()

  await page.getByRole('button', { name: /管理届次/ }).first().click()
  await expect(page).toHaveURL(/\/school\/editions\?competitionId=\d+$/)
  await expect(page.locator('.content')).toContainText('仅显示')
  await page.getByRole('button', { name: '编辑', exact: true }).first().click()
  const editionDialog = page.locator('.el-dialog').filter({ hasText: '新建/编辑届次' })
  await expect(editionDialog).toContainText('报名开始')
  await expect(editionDialog).toContainText('报名截止')
  await expect(editionDialog).toContainText('作品截止')
  await expect(editionDialog).toContainText('人数范围')
  await expect(editionDialog).toContainText('赛事总预算')
})

test('系统管理员维护类别并在学校竞赛表单中同步', async ({ page }) => {
  const suffix = Date.now().toString().slice(-6)
  const categoryName = `艺术工坊${suffix}`
  const renamedCategory = `艺术工坊类${suffix}`
  const competitionName = `类别同步测试竞赛${suffix}`
  await page.goto('/login')
  await page.locator('.test-account').filter({ hasText: 'admin' }).click()
  await Promise.all([
    page.waitForResponse(response =>
      response.url().includes('/api/auth/login') && response.request().method() === 'POST'
    ),
    page.getByRole('button', { name: /登\s*录/ }).click()
  ])

  await page.goto('/sys/dict')
  await page.getByRole('button', { name: '+ 新增类别' }).click()
  const createDialog = page.locator('.el-dialog').filter({ hasText: '新增竞赛类别' })
  await createDialog.locator('input').first().fill(categoryName)
  await createDialog.getByRole('button', { name: '保存' }).click()
  const categoryRow = page.locator('tr').filter({ hasText: categoryName }).first()
  await expect(categoryRow).toBeVisible()

  await categoryRow.getByRole('button', { name: '编辑' }).click()
  const editDialog = page.locator('.el-dialog').filter({ hasText: '编辑竞赛类别' })
  await editDialog.locator('input').first().fill(renamedCategory)
  await editDialog.getByRole('button', { name: '保存' }).click()
  const renamedRow = page.locator('tr').filter({ hasText: renamedCategory }).first()
  await expect(renamedRow).toBeVisible()

  await renamedRow.getByRole('button', { name: '停用' }).click()
  await page.getByRole('button', { name: '确定' }).click()
  await expect(renamedRow).toContainText('停用')

  await page.getByRole('button', { name: '退出' }).click()
  await page.locator('.test-account').filter({ hasText: 's001' }).click()
  await Promise.all([
    page.waitForResponse(response =>
      response.url().includes('/api/auth/login') && response.request().method() === 'POST'
    ),
    page.getByRole('button', { name: /登\s*录/ }).click()
  ])
  await page.goto('/school/contests')
  await page.getByRole('button', { name: '+ 新增竞赛' }).click()
  const competitionDialog = page.locator('.el-dialog').filter({ hasText: '新增竞赛 · 第 1 步' })
  await competitionDialog.locator('.el-form-item').filter({ hasText: '类别' }).locator('.el-select').click()
  const dropdown = page.locator('.el-select-dropdown:visible')
  await expect(dropdown.locator('.el-select-dropdown__item').first()).toBeVisible()
  await expect(dropdown).not.toContainText(renamedCategory)
  await page.keyboard.press('Escape')
  await competitionDialog.locator('.el-form-item').filter({ hasText: '名称' })
      .locator('input').fill(competitionName)
  await competitionDialog.locator('input[type="file"]').setInputFiles({
    name: '竞赛规则.pdf',
    mimeType: 'application/pdf',
    buffer: Buffer.from('%PDF-1.4')
  })
  await competitionDialog.getByRole('button', { name: '保存并继续配置届次' }).click()
  await expect(page).toHaveURL(/\/school\/editions\?competitionId=\d+&create=1$/)
  const editionDialog = page.locator('.el-dialog').filter({ hasText: '新建/编辑届次' })
  await expect(editionDialog).toBeVisible()
  const [editionSaveResponse] = await Promise.all([
    page.waitForResponse(response =>
      response.url().includes('/api/competition/edition') && response.request().method() === 'POST'
    ),
    editionDialog.getByRole('button', { name: '保存并开放报名' }).click()
  ])
  expect(editionSaveResponse.status()).toBe(200)
  const editionSaveBody = await editionSaveResponse.json()
  expect(editionSaveBody.code, JSON.stringify(editionSaveBody)).toBe(200)
  await expect(editionDialog).not.toBeVisible()

  await page.getByRole('button', { name: '退出' }).click()
  await page.locator('.test-account').filter({ hasText: '2023001' }).click()
  await Promise.all([
    page.waitForResponse(response =>
      response.url().includes('/api/auth/login') && response.request().method() === 'POST'
    ),
    page.getByRole('button', { name: /登\s*录/ }).click()
  ])
  await page.goto('/student/contests')
  await page.locator('.cc-title').filter({ hasText: competitionName }).click()
  await expect(page.getByText('竞赛附件', { exact: true })).toBeVisible()
  await expect(page.getByRole('button', { name: '查看 / 下载' })).toBeVisible()
})

function escapeRegex(value) {
  return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}
