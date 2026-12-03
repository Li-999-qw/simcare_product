<script setup>
import doctorPortrait from '../../assets/avatars/doctor.jpg';
import seniorPortrait from '../../assets/avatars/senior-doctor.jpg';
defineProps({ senior: Boolean });
</script>
<template>
  <span
    class="doctor-avatar"
    :class="{ senior }"
    role="img"
    :aria-label="senior ? '上级医师默认头像' : '医师默认头像'"
    ><img :src="senior ? seniorPortrait : doctorPortrait" alt="" aria-hidden="true" /></span>
</template>
<style scoped>
.doctor-avatar {
  display: inline-flex;
  width: 38px;
  height: 38px;
  flex: 0 0 38px;
  border-radius: 50%;
  overflow: hidden;
  box-shadow: 0 0 0 1px #d7e3eb;
  background: #e1edf9;
  vertical-align: middle;
}
.doctor-avatar.senior {
  box-shadow: 0 0 0 1px #c7e1d8;
}
.doctor-avatar img {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
}
</style>
