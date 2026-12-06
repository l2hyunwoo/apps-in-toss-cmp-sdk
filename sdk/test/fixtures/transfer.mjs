const transfer = settle => ({Transfer: {
  request: async () => settle({success: true, transferId: 'tr-1'}),
  getResult: async () => settle({transferId: 'tr-1', status: 'SUCCESS', amount: 1000, completedAt: '2026-12-06T10:00:00', expiredAt: '2026-12-06T10:10:00'}),
}});

export default {
  calls: {
    transferRequest: {
      payload: {amount: 1000, depositBankCode: 92, depositAccountNo: '1000'},
      invalid: [{amount: 0}, {amount: 1.5}, {amount: '1000'}, {depositBankCode: 92}, {depositAccountNo: '1'}, {depositBankCode: 92, depositAccountNo: ' '}, {depositBankCode: '92', depositAccountNo: '1'}],
      capability: 'TRANSFER', sdk: transfer, expect: {success: true, transferId: 'tr-1'},
    },
    transferResult: {payload: {transferId: 'tr-1'}, invalid: [{}, {transferId: ' '}, {transferId: 1}], capability: 'TRANSFER', sdk: transfer,
      expect: {transferId: 'tr-1', status: 'SUCCESS', amount: 1000, completedAt: '2026-12-06T10:00:00', expiredAt: '2026-12-06T10:10:00'}},
  },
  streams: {},
  absentInMin: ['TRANSFER'],
};
