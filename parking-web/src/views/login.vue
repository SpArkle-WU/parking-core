<template>
  <div class="login">
    <div class="login-box">
      <!-- 左侧装饰区 -->
      <div class="login-left">
        <div class="login-brand">
          <svg-icon icon-class="logo" class="brand-icon" />
          <h1 class="brand-title">{{ title }}</h1>
          <p class="brand-subtitle">停车运营 · 设备巡检</p>
        </div>
        <div class="brand-features">
          <div class="feature-item">
            <span class="feature-dot"></span>
            停车场与设备管理
          </div>
          <div class="feature-item">
            <span class="feature-dot"></span>
            告警与巡检跟踪
          </div>
          <div class="feature-item">
            <span class="feature-dot"></span>
            实时数据分析看板
          </div>
        </div>
      </div>

      <!-- 右侧登录表单 -->
      <div class="login-right">
        <div class="login-header">
          <h2>欢迎登录</h2>
          <p>请输入您的账号信息</p>
        </div>

        <el-form ref="loginForm" :model="loginForm" :rules="loginRules" class="login-form">
          <el-form-item prop="username">
            <el-input v-model="loginForm.username" type="text" placeholder="请输入账号" size="large" prefix-icon="User"
              clearable />
          </el-form-item>

          <el-form-item prop="password">
            <el-input v-model="loginForm.password" type="password" placeholder="请输入密码" size="large" prefix-icon="Lock"
              show-password @keyup.enter.native="handleLogin" />
          </el-form-item>

          <el-form-item prop="code" v-if="captchaEnabled">
            <div class="captcha-wrapper">
              <el-input v-model="loginForm.code" placeholder="请输入验证码" size="large" prefix-icon="Stamp"
                @keyup.enter.native="handleLogin" class="captcha-input" />
              <div class="captcha-image" @click="getCode">
                <img :src="codeUrl" alt="验证码" />
                <span class="captcha-refresh">刷新</span>
              </div>
            </div>
          </el-form-item>

          <div class="login-options">
            <el-checkbox v-model="loginForm.rememberMe">记住密码</el-checkbox>
            <span class="forgot-password">忘记密码？</span>
          </div>

          <el-button :loading="loading" type="primary" size="large" class="login-btn"
            @click.native.prevent="handleLogin">
            {{ loading ? '登录中...' : '登 录' }}
          </el-button>

          <div class="login-footer-text" v-if="register">
            还没有账号？<router-link class="register-link" :to="'/register'">立即注册</router-link>
          </div>
        </el-form>
      </div>
    </div>

    <!-- 底部版权 -->
    <div class="el-login-footer">
      <span>{{ footerContent }}</span>
    </div>
  </div>
</template>

<script>
import { getCodeImg } from "@/api/login"
import Cookies from "js-cookie"
import { encrypt, decrypt } from '@/utils/jsencrypt'
import defaultSettings from '@/settings'

export default {
  name: "Login",
  data() {
    return {
      title: process.env.VUE_APP_TITLE,
      footerContent: defaultSettings.footerContent,
      codeUrl: "",
      loginForm: {
        username: "admin",
        password: "admin123",
        rememberMe: false,
        code: "",
        uuid: ""
      },
      loginRules: {
        username: [
          { required: true, trigger: "blur", message: "请输入您的账号" }
        ],
        password: [
          { required: true, trigger: "blur", message: "请输入您的密码" }
        ],
        code: [{ required: true, trigger: "change", message: "请输入验证码" }]
      },
      loading: false,
      captchaEnabled: true,
      register: false,
      redirect: undefined
    }
  },
  watch: {
    $route: {
      handler: function (route) {
        this.redirect = route.query && route.query.redirect
      },
      immediate: true
    }
  },
  created() {
    this.getCode()
    this.getCookie()
  },
  methods: {
    getCode() {
      getCodeImg().then(res => {
        this.captchaEnabled = res.captchaEnabled === undefined ? true : res.captchaEnabled
        if (this.captchaEnabled) {
          this.codeUrl = "data:image/gif;base64," + res.img
          this.loginForm.uuid = res.uuid
        }
      })
    },
    getCookie() {
      const username = Cookies.get("username")
      const password = Cookies.get("password")
      const rememberMe = Cookies.get('rememberMe')
      this.loginForm = {
        username: username === undefined ? this.loginForm.username : username,
        password: password === undefined ? this.loginForm.password : decrypt(password),
        rememberMe: rememberMe === undefined ? false : Boolean(rememberMe)
      }
    },
    handleLogin() {
      this.$refs.loginForm.validate(valid => {
        if (valid) {
          this.loading = true
          if (this.loginForm.rememberMe) {
            Cookies.set("username", this.loginForm.username, { expires: 30 })
            Cookies.set("password", encrypt(this.loginForm.password), { expires: 30 })
            Cookies.set('rememberMe', this.loginForm.rememberMe, { expires: 30 })
          } else {
            Cookies.remove("username")
            Cookies.remove("password")
            Cookies.remove('rememberMe')
          }
          this.$store.dispatch("Login", this.loginForm).then(() => {
            this.$router.push({ path: this.redirect || "/" }).catch(() => { })
          }).catch(() => {
            this.loading = false
            if (this.captchaEnabled) {
              this.getCode()
            }
          })
        }
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.login {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: 100vh;
  background: linear-gradient(135deg, #0c1a3b 0%, #1a3a6b 50%, #2d5f8b 100%);
  position: relative;

  // 背景装饰光效
  &::before {
    content: '';
    position: absolute;
    top: -50%;
    right: -20%;
    width: 600px;
    height: 600px;
    background: radial-gradient(circle, rgba(100, 180, 255, 0.1) 0%, transparent 70%);
    border-radius: 50%;
    pointer-events: none;
  }

  &::after {
    content: '';
    position: absolute;
    bottom: -30%;
    left: -10%;
    width: 400px;
    height: 400px;
    background: radial-gradient(circle, rgba(255, 200, 100, 0.08) 0%, transparent 70%);
    border-radius: 50%;
    pointer-events: none;
  }
}

.login-box {
  display: flex;
  width: 880px;
  min-height: 520px;
  background: rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(20px);
  border-radius: 20px;
  box-shadow: 0 30px 80px rgba(0, 0, 0, 0.4), 0 0 0 1px rgba(255, 255, 255, 0.1);
  overflow: hidden;
  position: relative;
  z-index: 1;

  // 左侧装饰区
  .login-left {
    width: 380px;
    background: linear-gradient(145deg, #0f2b5a 0%, #1a4a8a 50%, #2d6db5 100%);
    padding: 50px 40px 40px 40px;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    color: #fff;
    position: relative;
    overflow: hidden;

    &::before {
      content: '';
      position: absolute;
      top: -100px;
      right: -100px;
      width: 300px;
      height: 300px;
      background: radial-gradient(circle, rgba(255, 255, 255, 0.06) 0%, transparent 70%);
      border-radius: 50%;
    }

    .login-brand {
      position: relative;
      z-index: 1;

      .brand-icon {
        font-size: 48px;
        color: #fff;
        margin-bottom: 16px;
        display: block;
      }

      .brand-title {
        font-size: 28px;
        font-weight: 700;
        letter-spacing: 2px;
        margin: 0 0 8px 0;
        background: linear-gradient(to right, #fff, #8fcbff);
        -webkit-background-clip: text;
        -webkit-text-fill-color: transparent;
      }

      .brand-subtitle {
        font-size: 14px;
        opacity: 0.7;
        letter-spacing: 4px;
        margin: 0;
        -webkit-text-fill-color: #fff;
      }
    }

    .brand-features {
      position: relative;
      z-index: 1;

      .feature-item {
        font-size: 14px;
        opacity: 0.8;
        padding: 8px 0;
        display: flex;
        align-items: center;
        gap: 12px;
        transition: opacity 0.3s;

        &:hover {
          opacity: 1;
        }

        .feature-dot {
          width: 6px;
          height: 6px;
          border-radius: 50%;
          background: #ffd700;
          flex-shrink: 0;
          box-shadow: 0 0 12px rgba(255, 215, 0, 0.4);
        }
      }
    }

    // 左下角装饰小点
    .login-left-decoration {
      position: absolute;
      bottom: 30px;
      left: 30px;
      display: flex;
      gap: 8px;

      span {
        width: 8px;
        height: 8px;
        border-radius: 50%;
        background: rgba(255, 255, 255, 0.15);

        &:nth-child(2) {
          background: rgba(255, 255, 255, 0.25);
        }

        &:nth-child(3) {
          background: rgba(255, 255, 255, 0.35);
        }
      }
    }
  }

  // 右侧登录区
  .login-right {
    flex: 1;
    padding: 50px 45px 40px 45px;
    display: flex;
    flex-direction: column;
    justify-content: center;

    .login-header {
      margin-bottom: 32px;

      h2 {
        font-size: 24px;
        font-weight: 600;
        color: #1a2a4a;
        margin: 0 0 6px 0;
      }

      p {
        font-size: 14px;
        color: #8c9ab5;
        margin: 0;
      }
    }

    .login-form {
      :deep(.el-form-item) {
        margin-bottom: 22px;
      }

      :deep(.el-input__wrapper) {
        border-radius: 10px;
        padding: 4px 16px;
        background: #f5f7fb;
        box-shadow: none !important;
        border: 1.5px solid transparent;
        transition: all 0.3s ease;

        &:hover {
          border-color: #d0d9e8;
        }

        &.is-focus {
          border-color: #2d6db5;
          background: #fff;
          box-shadow: 0 0 0 4px rgba(45, 109, 181, 0.08) !important;
        }
      }

      :deep(.el-input__inner) {
        height: 44px;
        line-height: 44px;
        font-size: 14px;

        &::placeholder {
          color: #b5c0d0;
        }
      }

      :deep(.el-input__prefix) {
        color: #8c9ab5;
        font-size: 18px;
        margin-right: 8px;
      }

      // 验证码
      .captcha-wrapper {
        display: flex;
        gap: 12px;
        align-items: center;

        .captcha-input {
          flex: 1;
        }

        .captcha-image {
          display: flex;
          align-items: center;
          gap: 10px;
          cursor: pointer;
          flex-shrink: 0;

          img {
            height: 44px;
            border-radius: 8px;
            border: 1.5px solid #e8ecf3;
          }

          .captcha-refresh {
            font-size: 12px;
            color: #8c9ab5;
            transition: color 0.3s;

            &:hover {
              color: #2d6db5;
            }
          }
        }
      }

      .login-options {
        display: flex;
        justify-content: space-between;
        align-items: center;
        margin-bottom: 28px;

        :deep(.el-checkbox__label) {
          color: #5a6a8a;
          font-size: 13px;
        }

        .forgot-password {
          font-size: 13px;
          color: #8c9ab5;
          cursor: pointer;
          transition: color 0.3s;

          &:hover {
            color: #2d6db5;
          }
        }
      }

      .login-btn {
        width: 100%;
        height: 46px;
        border-radius: 10px;
        font-size: 16px;
        font-weight: 600;
        letter-spacing: 2px;
        background: linear-gradient(135deg, #1a4a8a 0%, #2d6db5 100%);
        border: none;
        transition: all 0.3s ease;

        &:hover {
          transform: translateY(-1px);
          box-shadow: 0 8px 25px rgba(45, 109, 181, 0.35);
        }

        &:active {
          transform: translateY(0);
        }
      }

      .login-footer-text {
        text-align: center;
        font-size: 13px;
        color: #8c9ab5;
        margin-top: 20px;

        .register-link {
          color: #2d6db5;
          font-weight: 500;
          text-decoration: none;

          &:hover {
            text-decoration: underline;
          }
        }
      }
    }
  }
}

// 底部版权
.el-login-footer {
  position: fixed;
  bottom: 24px;
  left: 0;
  width: 100%;
  text-align: center;
  color: rgba(255, 255, 255, 0.4);
  font-size: 12px;
  letter-spacing: 1px;
  z-index: 1;
  pointer-events: none;
}

// 响应式
@media (max-width: 768px) {
  .login-box {
    flex-direction: column;
    width: 92%;
    max-width: 400px;
    min-height: auto;
    border-radius: 16px;

    .login-left {
      width: 100%;
      padding: 30px 24px 24px 24px;
      min-height: 140px;

      .brand-features {
        display: none;
      }

      .login-brand {
        .brand-title {
          font-size: 22px;
        }

        .brand-subtitle {
          font-size: 12px;
        }
      }
    }

    .login-right {
      padding: 30px 24px 30px 24px;

      .login-header h2 {
        font-size: 20px;
      }
    }
  }
}
</style>
