// 실제 송금처럼 보이지 않도록 화면을 닫은 거래(RESERVED)만 흉내 낸다.
const kstLocal = date => new Date(date.getTime() + 9 * 3_600_000).toISOString().slice(0, 19);

export default {
  Transfer: {
    request: async () => { console.info('[CMP] Mock transfer screen closed without sending.'); return {success: false, transferId: 'mock-transfer'}; },
    getResult: async ({transferId}) => ({transferId, status: 'RESERVED', amount: null, completedAt: null, expiredAt: kstLocal(new Date(Date.now() + 10 * 60_000))}),
  },
};
