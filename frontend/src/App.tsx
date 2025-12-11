import { UploadZone } from './components/feature/UploadZone';
import { ReceiptFeed } from './components/feature/ReceiptFeed';
import { AnalyticsDashboard } from './components/feature/AnalyticsDashboard';
import { Sparkles, History } from 'lucide-react';

function App() {
  return (
    <div className="min-h-screen bg-slate-50/50 p-6 md:p-12 font-sans">
      <div className="max-w-5xl mx-auto space-y-12">

        {/* Header */}
        <div className="space-y-2">
          <h1 className="text-3xl font-bold tracking-tight text-slate-900 flex items-center">
            <Sparkles className="w-8 h-8 mr-3 text-orange-500 fill-orange-100" />
            Receipt Scanner
          </h1>
          <p className="text-lg text-slate-600 max-w-2xl">
            Upload your physical receipts to automatically extract merchant data, dates, and spending patterns.
          </p>
        </div>

        {/* Upload Section */}
        <section className="space-y-4">
          <h2 className="text-xl font-semibold text-slate-800">New Scan</h2>
          <UploadZone />
        </section>

        {/* Feed Section */}
        <section className="space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-xl font-semibold text-slate-800 flex items-center">
              <History className="w-5 h-5 mr-2" />
              Recent Scans
            </h2>
          </div>
          <ReceiptFeed />
        </section>

        {/* Analytics Section */}
        <section className="space-y-4">
          <h2 className="text-xl font-semibold text-slate-800">Analytics</h2>
          <AnalyticsDashboard userId={1} />
        </section>

      </div>
    </div>
  );
}

export default App;
