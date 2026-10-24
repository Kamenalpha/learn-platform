// 首页右侧轮播舞台。自有动画放在 public/showcase/，src 使用 /showcase/文件名。
// type: 'scene' 使用内置动画；'video' 使用 MP4/WebM；'image' 使用静态海报。
// video 可设置 poster。替换素材时保留 id、title、description；to 与 action 对应真实入口。
export const homeShowcase = [
  { id: 'collect', type: 'scene', scene: 'library', title: '让零散资料，拥有秩序',
    description: '从一本教材开始，建立你的课程知识库。', label: '整理资料', to: '/kb', action: '整理我的教材' },
  { id: 'connect', type: 'scene', scene: 'connections', title: '每一个答案，都有来处',
    description: '从问题出发，沿着引用回到原文。', label: '连接知识', to: '/chat', action: '带着问题去学习' },
  { id: 'practice', type: 'scene', scene: 'practice', title: '在练习中，看见下一步',
    description: '测验、复盘、再练习，把理解留得更久。', label: '巩固理解', to: '/review', action: '查看我的复习安排' }
]
