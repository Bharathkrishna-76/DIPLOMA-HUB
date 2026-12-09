import express from 'express';
import cors from 'cors';
import helmet from 'helmet';
import rateLimit from 'express-rate-limit';
import admin from 'firebase-admin';
import { loadBackendSecrets } from './config/secrets.js';
import { materialsRouter } from './routes/materials.js';
import { adminRouter } from './routes/admin.js';

if (admin.apps.length === 0) {
  admin.initializeApp();
}

async function bootstrapServer() {
  const secrets = await loadBackendSecrets();
  const app = express();

  app.set('trust proxy', 1);
  app.use(helmet());
  app.use(express.json({ limit: '1mb' }));

  // Strict origin allowlist — never wildcard '*' on authenticated endpoints.
  app.use(
    cors({
      origin: (origin, callback) => {
        // Native mobile Android HTTP clients send no Origin header.
        if (!origin) {
          callback(null, true);
          return;
        }
        if (secrets.allowedOrigins.includes(origin)) {
          callback(null, true);
          return;
        }
        callback(new Error('Origin not allowed by CORS policy'));
      },
      credentials: false,
      methods: ['GET', 'POST', 'PUT', 'DELETE'],
      allowedHeaders: ['Authorization', 'Content-Type', 'X-Firebase-AppCheck', 'X-Bootstrap-Token'],
    }),
  );

  app.use(
    rateLimit({
      windowMs: 60 * 1000,
      max: 120,
      standardHeaders: true,
      legacyHeaders: false,
    }),
  );

  app.get('/healthz', (_req, res) => {
    res.json({ status: 'ok', service: 'diploma-study-hub-backend' });
  });

  app.use('/api/v1/materials', materialsRouter);
  app.use('/api/v1/admin', adminRouter);

  const port = Number(process.env.PORT ?? '8080');
  app.listen(port, () => {
    console.log(`Diploma Study Hub trusted backend listening on port ${port}`);
  });
}

bootstrapServer().catch((err) => {
  console.error('Fatal backend startup error:', err);
  process.exit(1);
});
