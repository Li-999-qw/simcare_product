import {test,expect} from '@playwright/test';
test('account and model menus navigate in both directions',async({page})=>{
 await page.addInitScript(()=>window.sessionStorage.setItem('simcare.auth.token','test-admin'));
 await page.route('**/api/v1/**',route=>{const path=new globalThis.URL(route.request().url()).pathname;let data={items:[],total:0,pending:0,stats:{total:0,students:0,teachers:0}};
 if(path.endsWith('/auth/me'))data={id:'1',permissionId:300,nickName:'管理员'};
 if(path.endsWith('/model-config'))data={selected:'bailian',bailianConfigured:true,deepseekConfigured:false};
 return route.fulfill({json:{code:'OK',data}});
 });
 await page.goto('/admin/accounts');
 await page.getByRole('link',{name:'模型配置'}).click();
 await expect(page).toHaveURL(/\/admin\/model-config$/);
 await expect(page.getByRole('heading',{name:'模型列表'})).toBeVisible();
 await page.getByRole('link',{name:'账号管理'}).click();
 await expect(page).toHaveURL(/\/admin\/accounts$/);
 await page.getByRole('link',{name:'模型配置'}).click();
 await expect(page.getByRole('heading',{name:'模型列表'})).toBeVisible();
});
