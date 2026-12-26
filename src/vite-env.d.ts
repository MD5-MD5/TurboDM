/// <reference types="vite/client" />

declare module 'virtual:turbodm-files' {
  export interface ProjectFile {
    path: string;
    content: string;
    size: number;
  }
  export const TURBODM_FILES: ProjectFile[];
}
