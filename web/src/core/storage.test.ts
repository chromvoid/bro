import 'fake-indexeddb/auto'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { prepareMobileTransfer } from './account'
import { Api } from './http'
import { LocalKeyLock, SubmissionJournal, type Submission } from './journal'
import { AccountStore, purgeAccount, StorageUnavailableError } from './storage'

const entry: Submission = {
  key: 'saved-send',
  method: 'POST',
  endpoint: '/v1/conversation/messages',
  lookup: '/v1/conversation/submissions/by-key/saved-send',
  found: 'accepted',
  body: '{"text":"synthetic"}',
  createdAt: 1,
  state: 'uncertain',
  response: null,
  failure: null,
  context: {},
}
const draft = { target: 'assistant', text: 'synthetic draft', revision: 1, updatedAt: 1 }

describe('AccountStore unavailable mode', () => {
  afterEach(() => vi.restoreAllMocks())

  it('keeps account identity and can close repeatedly without opening IndexedDB', () => {
    const opened = vi.spyOn(indexedDB, 'open')
    const store = AccountStore.unavailable('unavailable-user')
    expect(store).toBeInstanceOf(AccountStore)
    expect(store.userId).toBe('unavailable-user')
    expect(store.available).toBe(false)
    expect(() => {
      store.close()
      store.close()
    }).not.toThrow()
    expect(opened).not.toHaveBeenCalled()
  })

  const operations: Array<[string, (store: AccountStore) => Promise<unknown>]> = [
    ['submission', (store) => store.submission(entry.key)],
    ['saveSubmission', (store) => store.saveSubmission(entry)],
    ['deleteSubmission', (store) => store.deleteSubmission(entry.key)],
    ['submissions', (store) => store.submissions()],
    ['mobileSnapshot', (store) => store.mobileSnapshot()],
    ['draft', (store) => store.draft(draft.target)],
    ['saveDraft', (store) => store.saveDraft(draft)],
    ['deleteDraft', (store) => store.deleteDraft(draft.target)],
    ['value', (store) => store.value('events.cursor')],
    ['setValue', (store) => store.setValue('events.cursor', 10)],
  ]
  it.each(operations)(
    '%s rejects explicitly instead of inventing empty or temporary state',
    async (_name, operation) => {
      const store = AccountStore.unavailable('unavailable-user')
      const result = operation(store)
      expect(result).toBeInstanceOf(Promise)
      await expect(result).rejects.toBeInstanceOf(StorageUnavailableError)
      await expect(store.submissions()).rejects.toBeInstanceOf(StorageUnavailableError)
    },
  )

  it('does not change normal open failures into an empty account', async () => {
    vi.spyOn(indexedDB, 'open').mockImplementationOnce(() => {
      throw new DOMException('Storage denied', 'SecurityError')
    })
    await expect(AccountStore.open('denied-user')).rejects.toMatchObject({ name: 'SecurityError' })
  })

  it('keeps pending writes local and checks ownership', async () => {
    const user = 'transfer-user'
    const store = await AccountStore.open(user)
    const fetcher = vi.fn<typeof fetch>(async () => Response.json({}, { status: 404 }))
    const journal = new SubmissionJournal(store, new Api(fetcher), new LocalKeyLock())
    const account = { store, journal }
    const current = () => account
    const origin = location.origin
    try {
      const photo = { type: 'image/png', bytes: new Uint8Array([1, 2, 3]).buffer }
      const composer = { text: 'message', attempts: [{ photo }] }
      await store.setValue('assistant.composer', composer)
      await store.setValue('events.cursor', 42)
      await store.saveDraft(draft)
      await store.saveSubmission(entry)
      await expect(prepareMobileTransfer(current, 'another', origin)).rejects.toThrow()
      await expect(prepareMobileTransfer(current, user, 'https://other.invalid')).rejects.toThrow()
      expect(fetcher).not.toHaveBeenCalled()
      expect(await prepareMobileTransfer(current, user, origin)).toEqual({
        status: 'pending',
        pending: [entry.key],
      })
      expect(fetcher).toHaveBeenCalledOnce()
      expect(fetcher.mock.calls[0]?.[1]?.method).toBe('GET')
      expect((await store.submission(entry.key))?.body).toBe(entry.body)
      await store.saveSubmission({ ...entry, state: 'resolved' })
      expect(await prepareMobileTransfer(current, user, origin)).toEqual({
        status: 'ready',
        origin,
        userId: user,
        drafts: [draft],
        composer,
      })
      expect(await store.draft(draft.target)).toEqual(draft)
      let active = true
      vi.spyOn(store, 'mobileSnapshot').mockImplementationOnce(async () => {
        active = false
        return { drafts: [draft], submissions: [], composer }
      })
      const owner = () => (active ? account : null)
      await expect(prepareMobileTransfer(owner, user, origin)).rejects.toMatchObject({
        name: 'AbortError',
      })
    } finally {
      store.close()
      await purgeAccount(user)
    }
  })

  it('preserves the real journal, draft and cursor across an unavailable interval', async () => {
    const user = 'storage-persistence-test'
    let store = await AccountStore.open(user)
    try {
      expect(store.available).toBe(true)
      await store.saveSubmission(entry)
      await store.saveDraft(draft)
      await store.setValue('events.cursor', 7)
      store.close()

      const unavailable = AccountStore.unavailable(user)
      await expect(unavailable.deleteSubmission(entry.key)).rejects.toBeInstanceOf(
        StorageUnavailableError,
      )
      await expect(unavailable.saveDraft({ ...draft, text: 'replacement' })).rejects.toBeInstanceOf(
        StorageUnavailableError,
      )
      await expect(unavailable.setValue('events.cursor', 10)).rejects.toBeInstanceOf(
        StorageUnavailableError,
      )
      unavailable.close()

      store = await AccountStore.open(user)
      expect(await store.submission(entry.key)).toEqual(entry)
      expect(await store.submissions()).toEqual([entry])
      expect(await store.draft(draft.target)).toEqual(draft)
      expect(await store.value('events.cursor')).toBe(7)
      await store.deleteSubmission(entry.key)
      await store.deleteDraft(draft.target)
      expect(await store.submissions()).toEqual([])
      expect(await store.draft(draft.target)).toBeUndefined()
    } finally {
      store.close()
      await purgeAccount(user)
    }
  })
})
