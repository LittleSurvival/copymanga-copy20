import { existsSync } from 'node:fs'
import { execFileSync } from 'node:child_process'
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// CI supplies verified release data. On a fresh local checkout prepare it once.
if (!existsSync('generated/catalog.json')) {
    execFileSync('python', ['../.github/scripts/website_catalog.py'], { stdio: 'inherit' })
}

export default defineConfig({
    base: '/copymanga-copy20/',
    plugins: [react()],
})
