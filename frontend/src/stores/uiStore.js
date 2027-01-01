import { create } from 'zustand'

export const useUiStore = create((set) => ({
  saveModalOpen: false,
  lastSavedAt: 0,
  openSaveModal: () => set({ saveModalOpen: true }),
  closeSaveModal: () => set({ saveModalOpen: false }),
  markSaved: () => set({ lastSavedAt: Date.now() }),
}))
