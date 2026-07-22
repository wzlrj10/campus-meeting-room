import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const source = (path) => readFileSync(new URL(path, import.meta.url), 'utf8')

test('登录页不渲染静态运营数据或日程示例', () => {
  const loginView = source('../src/views/LoginView.vue')

  for (const marker of ['login-insight', 'insight-strip', 'day-board', 'schedule-line', 'flow-row']) {
    assert.equal(loginView.includes(marker), false, `不应包含 ${marker}`)
  }
})

test('导航品牌使用办公楼图标而非单字标记', () => {
  const navigation = source('../src/components/AppNavigation.vue')

  assert.match(navigation, /<OfficeBuilding\s*\/>/)
  assert.doesNotMatch(navigation, /class="brand-mark">会</)
})

test('全局主题提供深蓝绿和中性纸白 token', () => {
  const styles = source('../src/styles/main.css')

  for (const token of ['#fbfbf8', '#edf1ee', '#13292b', '#0d625d', '#084843', '#dcefe9', '#2b6fb8']) {
    assert.match(styles, new RegExp(token, 'i'))
  }
})
