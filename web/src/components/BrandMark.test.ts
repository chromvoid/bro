import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'
import { listening } from '@/app/voice'
import marks from '@/assets/bro/moods.json'
import BrandMark from './BrandMark.vue'
import { assistantMood } from './brandMood'

async function become(mood: typeof assistantMood.value) {
  assistantMood.value = mood
  await nextTick()
}

beforeEach(() => {
  vi.useFakeTimers()
})
afterEach(() => {
  assistantMood.value = 'ok'
  listening.value = false
  vi.useRealTimers()
})

describe('BrandMark', () => {
  it('keeps the avatar visible for every assistant state', async () => {
    const wrapper = mount(BrandMark)
    for (const mood of ['ok', 'thinking', 'done', 'oops'] as const) {
      await become(mood)
      const avatar = wrapper.get('[data-slot="brand-mark"]')
      expect(avatar.attributes('aria-hidden')).toBe('true')
      expect(avatar.attributes('data-mood')).toBe(mood)
      expect(avatar.attributes('data-gesture')).toBe(mood)
      expect(avatar.classes()).toContain('avatar')
    }
  })

  it('plays a result once and rests before the next idle gesture', async () => {
    const wrapper = mount(BrandMark)
    for (const mood of ['done', 'oops'] as const) {
      await become('thinking')
      await become(mood)
      await wrapper.get('.avatar').trigger('animationend')
      expect(wrapper.get('.avatar').attributes('data-gesture')).toBe('ok')
      expect(wrapper.get('.avatar').attributes('data-mood')).toBe(mood)
      vi.advanceTimersByTime(3999)
      await nextTick()
      expect(wrapper.get('.avatar').classes()).toContain('resting')
      vi.advanceTimersByTime(5001)
      await nextTick()
      expect(wrapper.get('.avatar').classes()).not.toContain('resting')
    }
  })

  it('gives recording priority and resumes the current mood when capture ends', async () => {
    const wrapper = mount(BrandMark)
    await wrapper.get('.avatar').trigger('animationend')
    listening.value = true
    await become('thinking')
    expect(wrapper.get('.avatar').attributes('data-gesture')).toBe('listening')
    expect(wrapper.get('.avatar').classes()).not.toContain('resting')
    listening.value = false
    await nextTick()
    expect(wrapper.get('.avatar').attributes('data-gesture')).toBe('thinking')
  })

  it('keeps a fixed mood outside the chat whatever the assistant is doing', async () => {
    const wrapper = mount(BrandMark, { props: { mood: 'ok' } })
    expect(wrapper.get('.mouth').attributes('d')).toBe(marks.ok)
    await become('thinking')
    await become('oops')
    expect(wrapper.get('svg').attributes('data-mood')).toBe('ok')
    expect(wrapper.get('.mouth').attributes('d')).toBe(marks.ok)
  })

  it('pairs every dot with a third of the smile drawn from as many points', () => {
    expect(marks.merge).toHaveLength(marks.thinking.length)
    for (const piece of marks.merge) {
      const count = (path: string) => path.match(/[ML]/g)?.length
      expect(count(piece.from)).toEqual(count(piece.to))
      expect(piece.from).toMatch(/Z$/)
      expect(piece.to).toMatch(/Z$/)
    }
  })
})
