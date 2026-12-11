import { get, post } from './http'
import type { CurrentUserRes, LoginRes } from '@/types'

export const authApi = {
  login(username: string, password: string) {
    return post<LoginRes>('/auth/login', { username, password })
  },
  me() {
    return get<CurrentUserRes>('/auth/me')
  }
}
