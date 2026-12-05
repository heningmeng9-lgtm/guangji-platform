import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { createRouter, createWebHistory } from 'vue-router'
import App from './App.vue'
import { installApiBase } from './product-api'
// Keep the initial WebView/browser payload small.  Camera vision, private
// albums and the admin tools are only fetched after a user navigates there.
const HomePage = () => import('./pages/HomePage.vue')
const StyleLibraryPage = () => import('./pages/StyleLibraryPage.vue')
const StyleDetailPage = () => import('./pages/StyleDetailPage.vue')
const FavoritesPage = () => import('./pages/FavoritesPage.vue')
const InspirationPage = () => import('./pages/InspirationPage.vue')
const MyMethodsPage = () => import('./pages/MyMethodsPage.vue')
const MyMethodDetailPage = () => import('./pages/MyMethodDetailPage.vue')
const MethodComposePage = () => import('./pages/MethodComposePage.vue')
const LegacyPlanPage = () => import('./pages/LegacyPlanPage.vue')
const CameraPage = () => import('./pages/CameraPage.vue')
const WorksPage = () => import('./pages/WorksPage.vue')
const AiHistoryPage = () => import('./pages/AiHistoryPage.vue')
const AssistantPage = () => import('./pages/AssistantPage.vue')
const AdminPage = () => import('./pages/AdminPage.vue')
const AdminOperationsPage = () => import('./pages/AdminOperationsPage.vue')
const AdminCreditOrdersPage = () => import('./pages/AdminCreditOrdersPage.vue')
const AdminContentPreviewPage = () => import('./pages/AdminContentPreviewPage.vue')
const Auth = () => import('./Auth.vue')
const PrivacyPage = () => import('./pages/PrivacyPage.vue')
const ProfilePage = () => import('./pages/ProfilePage.vue')
const NotificationsPage = () => import('./pages/NotificationsPage.vue')
const NotFoundPage = () => import('./pages/NotFoundPage.vue')
import './style.css'
import './product.css'
import './profile.css'
import { installInteractionFeedback } from './interaction-feedback'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: HomePage }, { path: '/styles', component: StyleLibraryPage }, { path: '/styles/:id', component: StyleDetailPage, meta: { backTo: '/styles' } },
    { path: '/favorites', component: FavoritesPage },
    { path: '/inspirations', component: InspirationPage }, { path: '/inspirations/visual', redirect: '/inspirations' }, { path: '/inspirations/text', redirect: '/inspirations' }, { path: '/my-methods', component: MyMethodsPage }, { path: '/my-methods/:id', component: MyMethodDetailPage, meta: { backTo: '/my-methods' } }, { path: '/ai/methods/new', component: MethodComposePage, meta: { backTo: '/inspirations' } }, { path: '/plans', redirect: '/my-methods' },
    { path: '/plans/new', redirect: '/inspirations' }, { path: '/plans/:id', component: LegacyPlanPage, meta: { backTo: '/my-methods' } },
    { path: '/assistant', component: AssistantPage }, { path: '/assistant/history/:id?', component: AiHistoryPage, meta: { backTo: '/assistant' } }, { path: '/camera', component: CameraPage }, { path: '/works', component: WorksPage },
    { path: '/admin', component: AdminPage }, { path: '/admin/styles/:id/preview', component: AdminContentPreviewPage, meta: { contentType: 'STYLE' } }, { path: '/admin/operations', component: AdminOperationsPage }, { path: '/admin/credit-orders', component: AdminCreditOrdersPage }, { path: '/admin/knowledge/:id/preview', component: AdminContentPreviewPage, meta: { contentType: 'KNOWLEDGE' } }, { path: '/profile', component: ProfilePage }, { path: '/profile/credits', redirect: '/profile' }, { path: '/profile/:section(profile|security|privacy)', component: ProfilePage }, { path: '/notifications', component: NotificationsPage }, { path: '/privacy', component: PrivacyPage }, { path: '/login', component: Auth },
    { path: '/download', redirect: '/' },
    { path: '/:pathMatch(.*)*', component: NotFoundPage },
  ], scrollBehavior: () => ({ top: 0 }),
})

// The admin area is an authenticated API surface.  Send visitors through the
// login flow first, while preserving the target so a successful login returns
// them to the page they originally requested.
router.beforeEach((to) => {
  if (to.path === '/profile' && to.query.tab === 'AI') return { path: '/profile', replace: true }
  if (to.path === '/profile' && to.query.tab === 'privacy') return { path: '/profile/privacy', replace: true }
  if (to.path.startsWith('/admin') && !sessionStorage.getItem('guangji_token')) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
})

// “灵感本” has focused child routes (/inspirations/visual and /inspirations/text)
// rather than a nested route record. Keep its top-level navigation item active
// for either child so it behaves like the rest of the primary navigation.
router.afterEach((to) => {
  window.requestAnimationFrame(() => {
    document.querySelector<HTMLAnchorElement>('.site-nav nav a[href="/inspirations"]')
      ?.classList.toggle('router-link-active', to.path.startsWith('/inspirations'))
  })
})

installApiBase()
installInteractionFeedback()
createApp(App).use(createPinia()).use(router).mount('#app')
