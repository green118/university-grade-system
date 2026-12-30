import { createRouter, createWebHistory } from 'vue-router'
import { authState, homeForRole, isAuthenticated } from '../stores/auth'
import AppLayout from '../components/AppLayout.vue'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true, title: '登录' },
  },
  {
    path: '/',
    component: AppLayout,
    children: [
      { path: '', redirect: () => homeForRole(authState.user?.role) },
      {
        path: 'admin/dashboard',
        name: 'admin-dashboard',
        component: () => import('../views/admin/AdminDashboard.vue'),
        meta: { roles: ['ADMIN'], section: '教务管理', title: '教务工作台', subtitle: '全局掌握教学运行与成绩审核进度' },
      },
      {
        path: 'admin/offerings',
        name: 'admin-offerings',
        component: () => import('../views/admin/OfferingsView.vue'),
        meta: { roles: ['ADMIN'], section: '教务管理', title: '教学班与成绩审核', subtitle: '编排开课任务，审核教师提交的成绩' },
      },
      {
        path: 'admin/appeals',
        name: 'admin-appeals',
        component: () => import('../views/admin/AppealsView.vue'),
        meta: { roles: ['ADMIN'], section: '教务管理', title: '成绩复查', subtitle: '受理学生成绩复查申请，退回更正或维持原成绩' },
      },
      {
        path: 'admin/statistics',
        name: 'admin-statistics',
        component: () => import('../views/admin/StatisticsView.vue'),
        meta: { roles: ['ADMIN'], section: '教务管理', title: '学业质量分析', subtitle: '按学期洞察成绩分布与专业表现' },
      },
      {
        path: 'admin/terms',
        name: 'admin-terms',
        component: () => import('../views/admin/TermsView.vue'),
        meta: { roles: ['ADMIN'], section: '基础数据', title: '学期管理', subtitle: '维护教学日历并设置当前学期' },
      },
      {
        path: 'admin/organization',
        name: 'admin-organization',
        component: () => import('../views/admin/OrganizationView.vue'),
        meta: { roles: ['ADMIN'], section: '基础数据', title: '院系与班级', subtitle: '维护学院、专业与行政班级的隶属关系' },
      },
      {
        path: 'admin/students',
        name: 'admin-students',
        component: () => import('../views/admin/StudentsView.vue'),
        meta: { roles: ['ADMIN'], section: '基础数据', title: '学生档案', subtitle: '管理在籍学生基本信息与所属班级' },
      },
      {
        path: 'admin/teachers',
        name: 'admin-teachers',
        component: () => import('../views/admin/TeachersView.vue'),
        meta: { roles: ['ADMIN'], section: '基础数据', title: '教师档案', subtitle: '维护教师工号、职称与所属学院' },
      },
      {
        path: 'admin/courses',
        name: 'admin-courses',
        component: () => import('../views/admin/CoursesView.vue'),
        meta: { roles: ['ADMIN'], section: '基础数据', title: '课程库', subtitle: '统一管理课程代码、类别、学分与学时' },
      },
      {
        path: 'admin/users',
        name: 'admin-users',
        component: () => import('../views/admin/UsersView.vue'),
        meta: { roles: ['ADMIN'], section: '系统管理', title: '账号与权限', subtitle: '为教务、教师和学生分配登录账号与档案绑定' },
      },
      {
        path: 'teacher/dashboard',
        name: 'teacher-dashboard',
        component: () => import('../views/teacher/TeacherDashboard.vue'),
        meta: { roles: ['TEACHER'], section: '教学管理', title: '教学工作台', subtitle: '聚焦本学期教学任务与成绩录入进度' },
      },
      {
        path: 'teacher/offerings',
        name: 'teacher-offerings',
        component: () => import('../views/teacher/TeacherOfferings.vue'),
        meta: { roles: ['TEACHER'], section: '教学管理', title: '我的教学班', subtitle: '按学期查看教学班与成绩提交状态' },
      },
      {
        path: 'teacher/offerings/:id',
        name: 'teacher-grade-entry',
        component: () => import('../views/teacher/GradeEntryView.vue'),
        meta: { roles: ['TEACHER'], section: '教学管理', title: '成绩录入与提交', subtitle: '录入平时、期中、期末成绩，提交教务审核' },
      },
      {
        path: 'student/dashboard',
        name: 'student-dashboard',
        component: () => import('../views/student/StudentDashboard.vue'),
        meta: { roles: ['STUDENT'], section: '学业中心', title: '学业概览', subtitle: '查看绩点、学分与最新成绩动态' },
      },
      {
        path: 'student/grades',
        name: 'student-grades',
        component: () => import('../views/student/StudentGrades.vue'),
        meta: { roles: ['STUDENT'], section: '学业中心', title: '成绩查询', subtitle: '按学期查看已发布课程成绩与考核构成' },
      },
      {
        path: 'student/transcript',
        name: 'student-transcript',
        component: () => import('../views/student/StudentTranscript.vue'),
        meta: { roles: ['STUDENT'], section: '学业中心', title: '成绩单', subtitle: '汇总在校期间各学期课程成绩与绩点' },
      },
      {
        path: 'student/appeals',
        name: 'student-appeals',
        component: () => import('../views/student/StudentAppeals.vue'),
        meta: { roles: ['STUDENT'], section: '学业中心', title: '复查申请', subtitle: '跟踪成绩复查进度与教务处理意见' },
      },
    ],
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach((to) => {
  const loggedIn = isAuthenticated()
  if (to.meta.public) {
    if (loggedIn) return homeForRole(authState.user.role)
    return true
  }
  if (!loggedIn) {
    return { name: 'login', query: to.fullPath && to.fullPath !== '/' ? { redirect: to.fullPath } : {} }
  }
  const roles = to.meta.roles
  if (roles && !roles.includes(authState.user.role)) {
    return homeForRole(authState.user.role)
  }
  return true
})

export default router
