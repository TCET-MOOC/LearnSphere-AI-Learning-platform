/**
 * Copy for the public top bar on pages other than the landing page (W8-14 course page, W8-15
 * instructor profile). Same wording as the landing header; the section links point back to the
 * landing page ("/#courses") because these pages have no such sections.
 */
export const PUBLIC_HEADER_BRAND = {
  learnsphereAiMark: 'LearnSphere AI Mark',
  learn: 'Learn',
  sphere: 'Sphere',
  ai: 'AI',
} as const;

export const PUBLIC_HEADER_COPY = {
  links: [
    { label: 'Explore courses', href: '/#courses' },
    { label: 'Departments', href: '/#departments' },
    { label: 'For colleges', href: '/#colleges' },
    { label: 'Teach with us', href: '/register', route: true },
  ] as { label: string; href: string; route?: boolean }[],
  logIn: 'Log in',
  signUpFree: 'Sign up free',
  signUpShort: 'Sign up',
  openMenu: 'Open menu',
  closeMenu: 'Close menu',
  menuLabel: 'Site menu',
} as const;
