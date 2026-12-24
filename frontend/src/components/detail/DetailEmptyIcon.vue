<template>
  <!-- 对齐原版 Detail/components/DetailEmpty/DetailEmptyIcon.tsx -->
  <div class="detail-empty-icon" aria-hidden="true">
    <svg
      class="file-icon"
      width="50"
      height="50"
      viewBox="0 0 50 50"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
    >
      <path
        d="M29.1666 4.16669V12.5C29.1666 13.6051 29.6056 14.6649 30.387 15.4463C31.1684 16.2277 32.2282 16.6667 33.3333 16.6667H41.6666M31.25 4.16669H12.5C11.3949 4.16669 10.3351 4.60567 9.5537 5.38708C8.7723 6.16848 8.33331 7.22829 8.33331 8.33335V41.6667C8.33331 42.7718 8.7723 43.8316 9.5537 44.613C10.3351 45.3944 11.3949 45.8334 12.5 45.8334H37.5C38.605 45.8334 39.6649 45.3944 40.4463 44.613C41.2277 43.8316 41.6666 42.7718 41.6666 41.6667V14.5834L31.25 4.16669Z"
        stroke="#0A0A0A"
        stroke-width="1.25"
        stroke-linecap="round"
        stroke-linejoin="round"
        stroke-dasharray="3 3"
      />
    </svg>

    <svg
      class="hand-icon"
      width="33"
      height="33"
      viewBox="0 0 33 33"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
    >
      <g clip-path="url(#detail-empty-hand-clip)">
        <path
          d="M15.512 14.385L12.8454 9.89897C12.8454 9.89897 11.9352 8.36782 10.4309 9.26202C8.92662 10.1562 9.83679 11.6874 9.83679 11.6874L13.6531 18.1075C13.6531 18.1075 11.2627 17.4172 10.1835 17.6524C9.82458 17.7307 9.32576 18.0613 8.89797 18.3897C8.41789 18.7583 8.44136 19.467 8.91035 19.8496L14.5955 24.4872C16.2227 25.8145 18.5059 25.9837 20.3109 24.9108L24.8266 22.2265C26.7255 21.0977 27.3499 18.6431 26.2211 16.7442L24.2522 13.4319C23.4795 12.132 21.86 11.6104 20.4738 12.2151L18.2844 13.1702L15.512 14.385Z"
          fill="#FAFAFA"
        />
        <path
          d="M15.512 14.385L12.8454 9.89897C12.8454 9.89897 11.9352 8.36782 10.4309 9.26202C8.92662 10.1562 9.83679 11.6874 9.83679 11.6874L13.6531 18.1075M15.512 14.385L16.2785 15.6744M15.512 14.385L18.2844 13.1702L20.4738 12.2151C21.86 11.6104 23.4795 12.132 24.2522 13.4319L26.2211 16.7442C27.3499 18.6431 26.7255 21.0977 24.8266 22.2265L20.3109 24.9108C18.5059 25.9837 16.2227 25.8145 14.5955 24.4872L8.91035 19.8496C8.44136 19.467 8.41789 18.7583 8.89797 18.3897C9.32576 18.0613 9.82458 17.7307 10.1835 17.6524C11.2627 17.4172 13.6531 18.1075 13.6531 18.1075M13.6531 18.1075L14.4675 19.4775"
          stroke="#0A0A0A"
          stroke-width="1.5"
          stroke-linecap="round"
          stroke-linejoin="round"
        />
      </g>
      <defs>
        <clipPath id="detail-empty-hand-clip">
          <rect
            width="24"
            height="24"
            fill="white"
            transform="translate(0 12.2634) rotate(-30.7287)"
          />
        </clipPath>
      </defs>
    </svg>
  </div>
</template>

<script>
export default {
  name: 'DetailEmptyIcon',
}
</script>

<style scoped>
.detail-empty-icon {
  position: relative;
  display: flex;
  width: 64px;
  height: 64px;
  align-items: center;
  justify-content: center;
}

.file-icon {
  display: block;
}

.hand-icon {
  position: absolute;
  right: 0;
  bottom: 0;
  animation: detail-empty-hand-bounce 2.4s ease-in-out infinite;
}

@keyframes detail-empty-hand-bounce {
  0%, 100% {
    transform: translate(0, 0);
  }
  50% {
    transform: translate(-3px, -4px);
  }
}
</style>
