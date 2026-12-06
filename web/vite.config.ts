import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react()],
  build: {
    rolldownOptions: {
      output: {
        // React, Mantine y las dependencias de recharts van en chunks aparte, sin subir el límite
        // de 500 kB (decisión 119). recharts y @mantine/charts quedan en el chunk del progreso.
        codeSplitting: {
          groups: [
            { name: 'react', test: /node_modules[\\/](react|react-dom|scheduler)[\\/]/ },
            { name: 'mantine', test: /node_modules[\\/]@mantine[\\/](core|hooks|notifications)[\\/]/ },
            {
              name: 'graficos',
              test: /node_modules[\\/](d3-[^\\/]+|victory-vendor|@reduxjs[\\/]toolkit|redux|react-redux|immer|reselect|es-toolkit|decimal\.js-light|eventemitter3)[\\/]/,
            },
          ],
        },
      },
    },
  },
  server: {
    // En desarrollo, la API corre aparte con ./mvnw spring-boot:run (decisión 87).
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    // Con todos los archivos en paralelo, algunos tests pasan los 5 s por defecto.
    testTimeout: 15000,
    // Con un proceso por núcleo, la carga hace que los menús y modales de Mantine tarden en abrir y fallen tests al azar.
    maxWorkers: 4,
  },
})
