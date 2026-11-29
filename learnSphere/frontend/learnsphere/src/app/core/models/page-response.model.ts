/** The backend's standard page envelope (`Dto/PageResponse`, P0-09; PLAN §6.2). */
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
